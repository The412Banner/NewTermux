package com.termux.terminal;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Tracks shell command marks (OSC 133 A/B/C/D and OSC 7) sent by a shell hook and turns the
 * output between them into command blocks. Used by the app's "shell cards" view.
 *
 * All methods run on the thread that feeds the emulator (the main thread in the app).
 */
public final class ShellIntegration {

    public static final int MAX_BLOCKS = 200;
    public static final int MAX_LINES_PER_BLOCK = 3000;

    /** One logical output line (wrapped rows joined) with style runs. */
    public static final class Line {
        public final String text;
        /** Start index into {@link #text} of each style run. */
        public final int[] runStarts;
        /** {@link TextStyle} encoded style of each run. */
        public final long[] runStyles;

        Line(String text, int[] runStarts, long[] runStyles) {
            this.text = text;
            this.runStarts = runStarts;
            this.runStyles = runStyles;
        }
    }

    public static final class Block {
        public final long id;
        public String command = "";
        public String cwd;
        public long startMs;
        /** 0 while the command runs. */
        public long endMs;
        /** Exit code, null while running or when the shell did not report one. */
        public Integer exitCode;
        public List<Line> lines = Collections.emptyList();
        public boolean truncated;
        long outputStartAbsRow;

        Block(long id) {
            this.id = id;
        }

        public boolean isRunning() {
            return endMs == 0;
        }
    }

    private final TerminalEmulator mEmulator;
    private final List<Block> mBlocks = new ArrayList<>();
    private Block mCurrent;
    private String mCwd;
    private boolean mSeenMarks;
    private long mVersion;
    private long mInputAbsRow = -1;
    private int mInputCol;
    private long mNextId = 1;

    ShellIntegration(TerminalEmulator emulator) {
        mEmulator = emulator;
    }

    /** True once the shell has sent at least one command mark. */
    public boolean hasMarks() {
        return mSeenMarks;
    }

    /** Changes every time a block starts, ends or the folder changes. */
    public long getVersion() {
        return mVersion;
    }

    public String getCwd() {
        return mCwd;
    }

    public List<Block> getBlocks() {
        return Collections.unmodifiableList(mBlocks);
    }

    /** The running command, or null when the shell waits at its prompt. */
    public Block getCurrent() {
        return mCurrent;
    }

    public void clearBlocks() {
        mBlocks.clear();
        mVersion++;
    }

    /** Output of the running command so far (last {@code maxLines} lines). */
    public List<Line> snapshotRunning(int maxLines) {
        Block b = mCurrent;
        if (b == null) return Collections.emptyList();
        long end = mEmulator.getAbsoluteScrollCount() + mEmulator.getCursorRow();
        boolean[] truncated = new boolean[1];
        return capture(b.outputStartAbsRow, end, true, maxLines, truncated);
    }

    void onCwd(String param) {
        String p = param == null ? "" : param;
        if (p.startsWith("file://")) {
            int slash = p.indexOf('/', 7);
            p = slash >= 0 ? p.substring(slash) : "/";
        }
        mCwd = percentDecode(p);
        mVersion++;
    }

    void onMark(String param) {
        if (param == null || param.isEmpty()) return;
        char kind = param.charAt(0);
        String rest = param.length() > 2 ? param.substring(2) : "";
        mSeenMarks = true;
        long absRow = mEmulator.getAbsoluteScrollCount() + mEmulator.getCursorRow();
        switch (kind) {
            case 'A': // prompt starts
                if (mCurrent != null) finish(null);
                break;
            case 'B': // prompt ends, user input starts
                mInputAbsRow = absRow;
                mInputCol = mEmulator.getCursorCol();
                break;
            case 'C': { // command output starts
                if (mCurrent != null) finish(null);
                Block b = new Block(mNextId++);
                b.cwd = mCwd;
                b.startMs = System.currentTimeMillis();
                String cmd = parseCommand(rest);
                b.command = cmd != null ? cmd : readInput(absRow);
                b.outputStartAbsRow = absRow;
                mCurrent = b;
                break;
            }
            case 'D': { // command finished
                Integer code = null;
                int end = rest.indexOf(';');
                String num = end >= 0 ? rest.substring(0, end) : rest;
                try {
                    if (!num.isEmpty()) code = Integer.parseInt(num.trim());
                } catch (NumberFormatException ignored) {
                }
                if (mCurrent != null) finish(code);
                break;
            }
            default:
                return;
        }
        mVersion++;
    }

    private void finish(Integer code) {
        Block b = mCurrent;
        mCurrent = null;
        if (b == null) return;
        b.endMs = System.currentTimeMillis();
        b.exitCode = code;
        long end = mEmulator.getAbsoluteScrollCount() + mEmulator.getCursorRow();
        boolean includeLast = mEmulator.getCursorCol() > 0;
        boolean[] truncated = new boolean[1];
        b.lines = capture(b.outputStartAbsRow, end, includeLast, MAX_LINES_PER_BLOCK, truncated);
        b.truncated = truncated[0];
        mBlocks.add(b);
        while (mBlocks.size() > MAX_BLOCKS) mBlocks.remove(0);
    }

    private String readInput(long outputAbsRow) {
        if (mInputAbsRow < 0) return "";
        TerminalBuffer buf = mEmulator.getMainBufferForIntegration();
        long scrolled = mEmulator.getAbsoluteScrollCount();
        int y1 = (int) (mInputAbsRow - scrolled);
        int y2 = (int) (outputAbsRow - scrolled) - 1;
        int minRow = -buf.getActiveTranscriptRows();
        if (y2 < y1) y2 = y1;
        if (y1 < minRow || y2 >= mEmulator.mRows) return "";
        try {
            return buf.getSelectedText(mInputCol, y1, mEmulator.mColumns - 1, y2).trim();
        } catch (RuntimeException e) {
            return "";
        }
    }

    private List<Line> capture(long startAbs, long endAbs, boolean includeEndRow, int maxLines, boolean[] truncated) {
        List<Line> out = new ArrayList<>();
        TerminalBuffer buf = mEmulator.getMainBufferForIntegration();
        long scrolled = mEmulator.getAbsoluteScrollCount();
        int y1 = (int) (startAbs - scrolled);
        int y2 = (int) (endAbs - scrolled);
        if (!includeEndRow) y2--;
        int minRow = -buf.getActiveTranscriptRows();
        int maxRow = mEmulator.mRows - 1;
        if (y1 < minRow) {
            y1 = minRow;
            truncated[0] = true;
        }
        if (y2 > maxRow) y2 = maxRow;
        if (y2 < y1) return out;
        if (y2 - y1 + 1 > maxLines) {
            y1 = y2 - maxLines + 1;
            truncated[0] = true;
        }

        StringBuilder text = new StringBuilder();
        List<Integer> starts = new ArrayList<>();
        List<Long> styles = new ArrayList<>();
        for (int row = y1; row <= y2; row++) {
            TerminalRow line;
            try {
                line = buf.allocateFullLineIfNecessary(buf.externalToInternalRow(row));
            } catch (RuntimeException e) {
                break;
            }
            appendRow(line, text, starts, styles);
            boolean wrapped = row < y2 && buf.getLineWrap(row);
            if (!wrapped) {
                out.add(makeLine(text, starts, styles));
                text.setLength(0);
                starts.clear();
                styles.clear();
            }
        }
        if (text.length() > 0) out.add(makeLine(text, starts, styles));
        // Drop trailing empty lines.
        while (!out.isEmpty() && out.get(out.size() - 1).text.isEmpty()) out.remove(out.size() - 1);
        return out;
    }

    private void appendRow(TerminalRow line, StringBuilder text, List<Integer> starts, List<Long> styles) {
        char[] chars = line.mText;
        int used = line.getSpaceUsed();
        int column = 0;
        int columns = mEmulator.mColumns;
        long lastStyle = Long.MIN_VALUE;
        if (!styles.isEmpty()) lastStyle = styles.get(styles.size() - 1);
        for (int i = 0; i < used; ) {
            char c = chars[i];
            int n = Character.isHighSurrogate(c) && i + 1 < used ? 2 : 1;
            int cp = n == 2 ? Character.toCodePoint(c, chars[i + 1]) : c;
            int w = WcWidth.width(cp);
            long style = line.getStyle(Math.min(Math.max(column, 0), columns - 1));
            if (style != lastStyle) {
                starts.add(text.length());
                styles.add(style);
                lastStyle = style;
            }
            text.append(chars, i, n);
            if (w > 0) column += w;
            i += n;
        }
    }

    private static Line makeLine(StringBuilder text, List<Integer> starts, List<Long> styles) {
        int len = text.length();
        while (len > 0 && text.charAt(len - 1) == ' ') len--;
        String s = text.substring(0, len);
        int count = 0;
        for (int i = 0; i < starts.size(); i++) if (starts.get(i) < len || (i == 0 && len == 0)) count++;
        int[] rs = new int[count];
        long[] st = new long[count];
        for (int i = 0; i < count; i++) {
            rs[i] = starts.get(i);
            st[i] = styles.get(i);
        }
        return new Line(s, rs, st);
    }

    /** Reads {@code cmdline_url=...} (percent encoded) or {@code cmdline=...} from an OSC 133;C payload. */
    static String parseCommand(String rest) {
        if (rest == null || rest.isEmpty()) return null;
        for (String part : rest.split(";")) {
            if (part.startsWith("cmdline_url=")) return percentDecode(part.substring(12));
            if (part.startsWith("cmdline=")) return part.substring(8);
        }
        return null;
    }

    static String percentDecode(String s) {
        if (s.indexOf('%') < 0) return s;
        ByteArrayOutputStream out = new ByteArrayOutputStream(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '%' && i + 2 < s.length()) {
                int hi = Character.digit(s.charAt(i + 1), 16);
                int lo = Character.digit(s.charAt(i + 2), 16);
                if (hi >= 0 && lo >= 0) {
                    out.write((hi << 4) | lo);
                    i += 2;
                    continue;
                }
            }
            byte[] b = String.valueOf(c).getBytes(StandardCharsets.UTF_8);
            out.write(b, 0, b.length);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
