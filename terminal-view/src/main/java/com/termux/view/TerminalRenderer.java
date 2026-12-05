package com.termux.view;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.Typeface;

import com.termux.terminal.TerminalBuffer;
import com.termux.terminal.TerminalEmulator;
import com.termux.terminal.TerminalRow;
import com.termux.terminal.TextStyle;
import com.termux.terminal.WcWidth;

/**
 * Renderer of a {@link TerminalEmulator} into a {@link Canvas}.
 * <p/>
 * Saves font metrics, so needs to be recreated each time the typeface or font size changes.
 */
public final class TerminalRenderer {

    final int mTextSize;
    final Typeface mTypeface;
    private final Paint mTextPaint = new Paint();

    /** The width of a single mono spaced character obtained by {@link Paint#measureText(String)} on a single 'X'. */
    final float mFontWidth;
    /** The {@link Paint#getFontSpacing()}. See http://www.fampennings.nl/maarten/android/08numgrid/font.png */
    final int mFontLineSpacing;
    /** The {@link Paint#ascent()}. See http://www.fampennings.nl/maarten/android/08numgrid/font.png */
    private final int mFontAscent;
    /** The {@link #mFontLineSpacing} + {@link #mFontAscent}. */
    final int mFontLineSpacingAndAscent;

    private final float[] asciiMeasures = new float[127];

    /** Row height factor (1 = font spacing). */
    final float mLineSpacing;
    /** Draw box drawing / block characters as shapes instead of font glyphs. */
    final boolean mSmoothBoxes;
    /** Height of the font itself (without extra line spacing). */
    private final int mGlyphHeight;
    /** Extra space above the glyph inside a row, half of the added line spacing. */
    private final int mTextOffsetY;
    private final Paint mBoxPaint = new Paint();
    private final Path mBoxPath = new Path();

    public TerminalRenderer(int textSize, Typeface typeface) {
        this(textSize, typeface, 1f, false);
    }

    public TerminalRenderer(int textSize, Typeface typeface, float lineSpacing, boolean smoothBoxes) {
        mTextSize = textSize;
        mTypeface = typeface;
        mLineSpacing = Math.max(1f, Math.min(2f, lineSpacing));
        mSmoothBoxes = smoothBoxes;

        mTextPaint.setTypeface(typeface);
        mTextPaint.setAntiAlias(true);
        mTextPaint.setTextSize(textSize);

        mGlyphHeight = (int) Math.ceil(mTextPaint.getFontSpacing());
        mFontLineSpacing = Math.max(mGlyphHeight, (int) Math.ceil(mGlyphHeight * mLineSpacing));
        mTextOffsetY = (mFontLineSpacing - mGlyphHeight) / 2;
        mFontAscent = (int) Math.ceil(mTextPaint.ascent());
        mFontLineSpacingAndAscent = mFontLineSpacing + mFontAscent;
        mFontWidth = mTextPaint.measureText("X");
        mBoxPaint.setAntiAlias(false);

        StringBuilder sb = new StringBuilder(" ");
        for (int i = 0; i < asciiMeasures.length; i++) {
            sb.setCharAt(0, (char) i);
            asciiMeasures[i] = mTextPaint.measureText(sb, 0, 1);
        }
    }

    /** Render the terminal to a canvas with at a specified row scroll, and an optional rectangular selection. */
    public final void render(TerminalEmulator mEmulator, Canvas canvas, int topRow,
                             int selectionY1, int selectionY2, int selectionX1, int selectionX2) {
        final boolean reverseVideo = mEmulator.isReverseVideo();
        final int endRow = topRow + mEmulator.mRows;
        final int columns = mEmulator.mColumns;
        final int cursorCol = mEmulator.getCursorCol();
        final int cursorRow = mEmulator.getCursorRow();
        final boolean cursorVisible = mEmulator.shouldCursorBeVisible();
        final TerminalBuffer screen = mEmulator.getScreen();
        final int[] palette = mEmulator.mColors.mCurrentColors;
        final int cursorShape = mEmulator.getCursorStyle();

        if (reverseVideo)
            canvas.drawColor(palette[TextStyle.COLOR_INDEX_FOREGROUND], PorterDuff.Mode.SRC);

        float heightOffset = mFontLineSpacingAndAscent;
        for (int row = topRow; row < endRow; row++) {
            heightOffset += mFontLineSpacing;

            final int cursorX = (row == cursorRow && cursorVisible) ? cursorCol : -1;
            int selx1 = -1, selx2 = -1;
            if (row >= selectionY1 && row <= selectionY2) {
                if (row == selectionY1) selx1 = selectionX1;
                selx2 = (row == selectionY2) ? selectionX2 : mEmulator.mColumns;
            }

            TerminalRow lineObject = screen.allocateFullLineIfNecessary(screen.externalToInternalRow(row));
            final char[] line = lineObject.mText;
            final int charsUsedInLine = lineObject.getSpaceUsed();

            long lastRunStyle = 0;
            boolean lastRunInsideCursor = false;
            boolean lastRunInsideSelection = false;
            int lastRunStartColumn = -1;
            int lastRunStartIndex = 0;
            boolean lastRunFontWidthMismatch = false;
            int currentCharIndex = 0;
            float measuredWidthForRun = 0.f;

            for (int column = 0; column < columns; ) {
                final char charAtIndex = line[currentCharIndex];
                final boolean charIsHighsurrogate = Character.isHighSurrogate(charAtIndex);
                final int charsForCodePoint = charIsHighsurrogate ? 2 : 1;
                final int codePoint = charIsHighsurrogate ? Character.toCodePoint(charAtIndex, line[currentCharIndex + 1]) : charAtIndex;
                final int codePointWcWidth = WcWidth.width(codePoint);
                final boolean insideCursor = (cursorX == column || (codePointWcWidth == 2 && cursorX == column + 1));
                final boolean insideSelection = column >= selx1 && column <= selx2;
                final long style = lineObject.getStyle(column);

                // Check if the measured text width for this code point is not the same as that expected by wcwidth().
                // This could happen for some fonts which are not truly monospace, or for more exotic characters such as
                // smileys which android font renders as wide.
                // If this is detected, we draw this code point scaled to match what wcwidth() expects.
                final float measuredCodePointWidth = (codePoint < asciiMeasures.length) ? asciiMeasures[codePoint] : mTextPaint.measureText(line,
                    currentCharIndex, charsForCodePoint);
                final boolean fontWidthMismatch = Math.abs(measuredCodePointWidth / mFontWidth - codePointWcWidth) > 0.01;

                if (style != lastRunStyle || insideCursor != lastRunInsideCursor || insideSelection != lastRunInsideSelection || fontWidthMismatch || lastRunFontWidthMismatch) {
                    if (column == 0) {
                        // Skip first column as there is nothing to draw, just record the current style.
                    } else {
                        final int columnWidthSinceLastRun = column - lastRunStartColumn;
                        final int charsSinceLastRun = currentCharIndex - lastRunStartIndex;
                        int cursorColor = lastRunInsideCursor ? mEmulator.mColors.mCurrentColors[TextStyle.COLOR_INDEX_CURSOR] : 0;
                        boolean invertCursorTextColor = false;
                        if (lastRunInsideCursor && cursorShape == TerminalEmulator.TERMINAL_CURSOR_STYLE_BLOCK) {
                            invertCursorTextColor = true;
                        }
                        drawTextRun(canvas, line, palette, heightOffset, lastRunStartColumn, columnWidthSinceLastRun,
                            lastRunStartIndex, charsSinceLastRun, measuredWidthForRun,
                            cursorColor, cursorShape, lastRunStyle, reverseVideo || invertCursorTextColor || lastRunInsideSelection);
                    }
                    measuredWidthForRun = 0.f;
                    lastRunStyle = style;
                    lastRunInsideCursor = insideCursor;
                    lastRunInsideSelection = insideSelection;
                    lastRunStartColumn = column;
                    lastRunStartIndex = currentCharIndex;
                    lastRunFontWidthMismatch = fontWidthMismatch;
                }
                measuredWidthForRun += measuredCodePointWidth;
                column += codePointWcWidth;
                currentCharIndex += charsForCodePoint;
                while (currentCharIndex < charsUsedInLine && WcWidth.width(line, currentCharIndex) <= 0) {
                    // Eat combining chars so that they are treated as part of the last non-combining code point,
                    // instead of e.g. being considered inside the cursor in the next run.
                    currentCharIndex += Character.isHighSurrogate(line[currentCharIndex]) ? 2 : 1;
                }
            }

            final int columnWidthSinceLastRun = columns - lastRunStartColumn;
            final int charsSinceLastRun = currentCharIndex - lastRunStartIndex;
            int cursorColor = lastRunInsideCursor ? mEmulator.mColors.mCurrentColors[TextStyle.COLOR_INDEX_CURSOR] : 0;
            boolean invertCursorTextColor = false;
            if (lastRunInsideCursor && cursorShape == TerminalEmulator.TERMINAL_CURSOR_STYLE_BLOCK) {
                invertCursorTextColor = true;
            }
            drawTextRun(canvas, line, palette, heightOffset, lastRunStartColumn, columnWidthSinceLastRun, lastRunStartIndex, charsSinceLastRun,
                measuredWidthForRun, cursorColor, cursorShape, lastRunStyle, reverseVideo || invertCursorTextColor || lastRunInsideSelection);
        }
    }

    private void drawTextRun(Canvas canvas, char[] text, int[] palette, float y, int startColumn, int runWidthColumns,
                             int startCharIndex, int runWidthChars, float mes, int cursor, int cursorStyle,
                             long textStyle, boolean reverseVideo) {
        int foreColor = TextStyle.decodeForeColor(textStyle);
        final int effect = TextStyle.decodeEffect(textStyle);
        int backColor = TextStyle.decodeBackColor(textStyle);
        final boolean bold = (effect & (TextStyle.CHARACTER_ATTRIBUTE_BOLD | TextStyle.CHARACTER_ATTRIBUTE_BLINK)) != 0;
        final boolean underline = (effect & TextStyle.CHARACTER_ATTRIBUTE_UNDERLINE) != 0;
        final boolean italic = (effect & TextStyle.CHARACTER_ATTRIBUTE_ITALIC) != 0;
        final boolean strikeThrough = (effect & TextStyle.CHARACTER_ATTRIBUTE_STRIKETHROUGH) != 0;
        final boolean dim = (effect & TextStyle.CHARACTER_ATTRIBUTE_DIM) != 0;

        if ((foreColor & 0xff000000) != 0xff000000) {
            // Let bold have bright colors if applicable (one of the first 8):
            if (bold && foreColor >= 0 && foreColor < 8) foreColor += 8;
            foreColor = palette[foreColor];
        }

        if ((backColor & 0xff000000) != 0xff000000) {
            backColor = palette[backColor];
        }

        // Reverse video here if _one and only one_ of the reverse flags are set:
        final boolean reverseVideoHere = reverseVideo ^ (effect & (TextStyle.CHARACTER_ATTRIBUTE_INVERSE)) != 0;
        if (reverseVideoHere) {
            int tmp = foreColor;
            foreColor = backColor;
            backColor = tmp;
        }

        float left = startColumn * mFontWidth;
        float right = left + runWidthColumns * mFontWidth;

        mes = mes / mFontWidth;
        boolean savedMatrix = false;
        if (Math.abs(mes - runWidthColumns) > 0.01) {
            canvas.save();
            canvas.scale(runWidthColumns / mes, 1.f);
            left *= mes / runWidthColumns;
            right *= mes / runWidthColumns;
            savedMatrix = true;
        }

        if (backColor != palette[TextStyle.COLOR_INDEX_BACKGROUND]) {
            // Only draw non-default background.
            mTextPaint.setColor(backColor);
            canvas.drawRect(left, y - mFontLineSpacingAndAscent + mFontAscent, right, y, mTextPaint);
        }

        if (cursor != 0) {
            mTextPaint.setColor(cursor);
            // Cursor covers the glyph area; with extra line spacing that is the middle of the row.
            float glyphTop = y - mFontLineSpacing + mTextOffsetY;
            float glyphBottom = glyphTop + mGlyphHeight;
            float cursorTop = glyphTop;
            float cursorRight = right;
            if (cursorStyle == TerminalEmulator.TERMINAL_CURSOR_STYLE_UNDERLINE) cursorTop = glyphBottom - mGlyphHeight / 4f;
            else if (cursorStyle == TerminalEmulator.TERMINAL_CURSOR_STYLE_BAR) cursorRight -= ((right - left) * 3) / 4.;
            canvas.drawRect(left, cursorTop, cursorRight, glyphBottom, mTextPaint);
        }

        if ((effect & TextStyle.CHARACTER_ATTRIBUTE_INVISIBLE) == 0) {
            if (dim) {
                int red = (0xFF & (foreColor >> 16));
                int green = (0xFF & (foreColor >> 8));
                int blue = (0xFF & foreColor);
                // Dim color handling used by libvte which in turn took it from xterm
                // (https://bug735245.bugzilla-attachments.gnome.org/attachment.cgi?id=284267):
                red = red * 2 / 3;
                green = green * 2 / 3;
                blue = blue * 2 / 3;
                foreColor = 0xFF000000 + (red << 16) + (green << 8) + blue;
            }

            mTextPaint.setFakeBoldText(bold);
            mTextPaint.setUnderlineText(underline);
            mTextPaint.setTextSkewX(italic ? -0.35f : 0.f);
            mTextPaint.setStrikeThruText(strikeThrough);
            mTextPaint.setColor(foreColor);

            if (mSmoothBoxes && hasSmoothChars(text, startCharIndex, runWidthChars)) {
                // Draw shapes in unscaled cell coordinates.
                if (savedMatrix) {
                    canvas.restore();
                    savedMatrix = false;
                }
                drawRunSmooth(canvas, text, startCharIndex, runWidthChars, startColumn, y, foreColor);
            } else {
                // The text alignment is the default Paint.Align.LEFT.
                canvas.drawTextRun(text, startCharIndex, runWidthChars, startCharIndex, runWidthChars, left, y - mFontLineSpacingAndAscent + mTextOffsetY, false, mTextPaint);
            }
        }

        if (savedMatrix) canvas.restore();
    }

    // ------------------------------------------------------------------ smooth box drawing

    /** Arms per box char 0x2500..0x257F as "LURD" digits (0 none, 1 light, 2 heavy); "x" = special or font. */
    private static final String[] BOX_ARMS = {
        // 2500
        "1010", "2020", "0101", "0202", "1010", "2020", "0101", "0202",
        "1010", "2020", "0101", "0202", "0011", "0021", "0012", "0022",
        // 2510
        "1001", "2001", "1002", "2002", "0110", "0120", "0210", "0220",
        "1100", "2100", "1200", "2200", "0111", "0121", "0211", "0112",
        // 2520
        "0212", "0221", "0122", "0222", "1101", "2101", "1201", "1102",
        "1202", "2201", "2102", "2202", "1011", "2011", "1021", "2021",
        // 2530
        "1012", "2012", "1022", "2022", "1110", "2110", "1120", "2120",
        "1210", "2210", "1220", "2220", "1111", "2111", "1121", "2121",
        // 2540
        "1211", "1112", "1212", "2211", "1221", "2112", "1122", "2221",
        "2122", "2212", "1222", "2222", "1010", "2020", "0101", "0202",
        // 2550 (double lines: font)
        "x", "x", "x", "x", "x", "x", "x", "x", "x", "x", "x", "x", "x", "x", "x", "x",
        // 2560 (double lines: font; 256D-2570 arcs; 2571-2573 diagonals)
        "x", "x", "x", "x", "x", "x", "x", "x", "x", "x", "x", "x", "x", "a", "a", "a",
        // 2570
        "a", "d", "d", "d", "1000", "0100", "0010", "0001",
        "2000", "0200", "0020", "0002", "1020", "0102", "2010", "0201",
    };

    private static boolean isSmoothChar(int c) {
        if (c == 0x23BF) return true; // ⎿ (used by Claude Code)
        if (c >= 0x2580 && c <= 0x259F) return true; // block elements
        if (c >= 0x2500 && c <= 0x257F) return !"x".equals(BOX_ARMS[c - 0x2500]);
        return false;
    }

    private static boolean hasSmoothChars(char[] text, int start, int count) {
        for (int i = start; i < start + count; i++) {
            if (isSmoothChar(text[i])) return true;
        }
        return false;
    }

    private void drawRunSmooth(Canvas canvas, char[] text, int start, int count, int startColumn, float y, int color) {
        final float cellTop = y - mFontLineSpacing;
        final int end = start + count;
        int column = startColumn;
        int i = start;
        while (i < end) {
            char c = text[i];
            int n = (Character.isHighSurrogate(c) && i + 1 < end) ? 2 : 1;
            int codePoint = n == 2 ? Character.toCodePoint(c, text[i + 1]) : c;
            int j = i + n;
            while (j < end && WcWidth.width(text, j) <= 0) j += Character.isHighSurrogate(text[j]) ? 2 : 1;
            int w = WcWidth.width(codePoint);
            if (w <= 0) w = 1;
            float left = column * mFontWidth;
            float right = left + w * mFontWidth;
            if (!(isSmoothChar(codePoint) && drawSmoothChar(canvas, codePoint, left, cellTop, right, y, color))) {
                canvas.drawTextRun(text, i, j - i, i, j - i, left, y - mFontLineSpacingAndAscent + mTextOffsetY, false, mTextPaint);
            }
            column += w;
            i = j;
        }
    }

    private boolean drawSmoothChar(Canvas canvas, int c, float l, float t, float r, float b, int color) {
        final int L = Math.round(l), R = Math.round(r), T = Math.round(t), B = Math.round(b);
        final int W = Math.max(1, R - L), H = Math.max(1, B - T);
        mBoxPaint.setColor(color);
        mBoxPaint.setStyle(Paint.Style.FILL);
        mBoxPaint.setAntiAlias(false);

        if (c >= 0x2580 && c <= 0x259F) {
            drawBlockElement(canvas, c, L, T, R, B, W, H, color);
            return true;
        }

        final int light = Math.max(1, Math.round(mFontWidth / 8f));
        final int heavy = Math.max(light + 1, light * 2);
        final int cx = L + W / 2;
        final int cy = T + H / 2;

        if (c == 0x23BF || (c >= 0x256D && c <= 0x2570)) {
            float vc = (cx - light / 2) + light / 2f;
            float hc = (cy - light / 2) + light / 2f;
            float rad = Math.min(W / 2f, H / 2f);
            mBoxPaint.setStyle(Paint.Style.STROKE);
            mBoxPaint.setStrokeWidth(light);
            mBoxPaint.setAntiAlias(true);
            mBoxPath.reset();
            switch (c) {
                case 0x256D: // ╭
                    mBoxPath.moveTo(vc, B); mBoxPath.lineTo(vc, hc + rad); mBoxPath.quadTo(vc, hc, vc + rad, hc); mBoxPath.lineTo(R, hc);
                    break;
                case 0x256E: // ╮
                    mBoxPath.moveTo(vc, B); mBoxPath.lineTo(vc, hc + rad); mBoxPath.quadTo(vc, hc, vc - rad, hc); mBoxPath.lineTo(L, hc);
                    break;
                case 0x256F: // ╯
                    mBoxPath.moveTo(vc, T); mBoxPath.lineTo(vc, hc - rad); mBoxPath.quadTo(vc, hc, vc - rad, hc); mBoxPath.lineTo(L, hc);
                    break;
                case 0x2570: // ╰
                    mBoxPath.moveTo(vc, T); mBoxPath.lineTo(vc, hc - rad); mBoxPath.quadTo(vc, hc, vc + rad, hc); mBoxPath.lineTo(R, hc);
                    break;
                default: { // ⎿: like ╰ but starting a little below the row top
                    float r2 = Math.min(W * 0.45f, H / 3f);
                    mBoxPath.moveTo(vc, T + H * 0.12f); mBoxPath.lineTo(vc, hc - r2); mBoxPath.quadTo(vc, hc, vc + r2, hc); mBoxPath.lineTo(R, hc);
                }
            }
            canvas.drawPath(mBoxPath, mBoxPaint);
            mBoxPaint.setStyle(Paint.Style.FILL);
            return true;
        }

        String arms = BOX_ARMS[c - 0x2500];
        if ("d".equals(arms)) { // ╱ ╲ ╳
            mBoxPaint.setStyle(Paint.Style.STROKE);
            mBoxPaint.setStrokeWidth(light);
            mBoxPaint.setAntiAlias(true);
            if (c == 0x2571 || c == 0x2573) canvas.drawLine(R, T, L, B, mBoxPaint);
            if (c == 0x2572 || c == 0x2573) canvas.drawLine(L, T, R, B, mBoxPaint);
            mBoxPaint.setStyle(Paint.Style.FILL);
            return true;
        }
        if (arms.length() != 4) return false;

        final int wl = armWidth(arms.charAt(0), light, heavy);
        final int wu = armWidth(arms.charAt(1), light, heavy);
        final int wr = armWidth(arms.charAt(2), light, heavy);
        final int wd = armWidth(arms.charAt(3), light, heavy);
        final int maxV = Math.max(wu, wd);
        final int maxH = Math.max(wl, wr);
        final int vLeft = cx - maxV / 2, vRight = vLeft + maxV;
        final int hTop = cy - maxH / 2, hBottom = hTop + maxH;

        int dashes = 0;
        if (c >= 0x2504 && c <= 0x2507) dashes = 3;
        else if (c >= 0x2508 && c <= 0x250B) dashes = 4;
        else if (c >= 0x254C && c <= 0x254F) dashes = 2;

        if (dashes > 0) {
            boolean horizontal = wl > 0;
            int w = horizontal ? wl : wu;
            float seg = (horizontal ? W : H) / (float) dashes;
            for (int k = 0; k < dashes; k++) {
                float a = k * seg + seg * 0.15f;
                float z = a + seg * 0.7f;
                if (horizontal) canvas.drawRect(L + a, cy - w / 2, L + z, cy - w / 2 + w, mBoxPaint);
                else canvas.drawRect(cx - w / 2, T + a, cx - w / 2 + w, T + z, mBoxPaint);
            }
            return true;
        }

        if (wl > 0) canvas.drawRect(L, cy - wl / 2, maxV > 0 ? vRight : cx, cy - wl / 2 + wl, mBoxPaint);
        if (wr > 0) canvas.drawRect(maxV > 0 ? vLeft : cx, cy - wr / 2, R, cy - wr / 2 + wr, mBoxPaint);
        if (wu > 0) canvas.drawRect(cx - wu / 2, T, cx - wu / 2 + wu, maxH > 0 ? hBottom : cy, mBoxPaint);
        if (wd > 0) canvas.drawRect(cx - wd / 2, maxH > 0 ? hTop : cy, cx - wd / 2 + wd, B, mBoxPaint);
        return true;
    }

    private static int armWidth(char code, int light, int heavy) {
        return code == '1' ? light : code == '2' ? heavy : 0;
    }

    private void drawBlockElement(Canvas canvas, int c, int L, int T, int R, int B, int W, int H, int color) {
        final int mx = L + W / 2, my = T + H / 2;
        if (c == 0x2580) { canvas.drawRect(L, T, R, my, mBoxPaint); return; }
        if (c >= 0x2581 && c <= 0x2588) { // lower 1/8 .. full
            int eighths = c - 0x2580;
            canvas.drawRect(L, B - Math.round(H * eighths / 8f), R, B, mBoxPaint);
            return;
        }
        if (c >= 0x2589 && c <= 0x258F) { // left 7/8 .. 1/8
            int eighths = 0x2590 - c;
            canvas.drawRect(L, T, L + Math.round(W * eighths / 8f), B, mBoxPaint);
            return;
        }
        if (c == 0x2590) { canvas.drawRect(mx, T, R, B, mBoxPaint); return; }
        if (c >= 0x2591 && c <= 0x2593) { // shades
            int alpha = c == 0x2591 ? 64 : c == 0x2592 ? 128 : 192;
            mBoxPaint.setColor((color & 0x00FFFFFF) | (alpha << 24));
            canvas.drawRect(L, T, R, B, mBoxPaint);
            mBoxPaint.setColor(color);
            return;
        }
        if (c == 0x2594) { canvas.drawRect(L, T, R, T + Math.max(1, Math.round(H / 8f)), mBoxPaint); return; }
        if (c == 0x2595) { canvas.drawRect(R - Math.max(1, Math.round(W / 8f)), T, R, B, mBoxPaint); return; }
        // Quadrants 0x2596..0x259F: bits UL=1, UR=2, LL=4, LR=8
        final int[] quads = {4, 8, 1, 13, 9, 7, 11, 2, 6, 14};
        int q = quads[c - 0x2596];
        if ((q & 1) != 0) canvas.drawRect(L, T, mx, my, mBoxPaint);
        if ((q & 2) != 0) canvas.drawRect(mx, T, R, my, mBoxPaint);
        if ((q & 4) != 0) canvas.drawRect(L, my, mx, B, mBoxPaint);
        if ((q & 8) != 0) canvas.drawRect(mx, my, R, B, mBoxPaint);
    }

    public float getFontWidth() {
        return mFontWidth;
    }

    public int getFontLineSpacing() {
        return mFontLineSpacing;
    }
}
