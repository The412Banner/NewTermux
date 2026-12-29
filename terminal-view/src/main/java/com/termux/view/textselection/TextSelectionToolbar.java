package com.termux.view.textselection;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.Log;
import android.util.TypedValue;
import android.view.ActionMode;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.PopupWindow;
import android.widget.TextView;

import androidx.annotation.RequiresApi;

import com.termux.view.TerminalView;

/**
 * The Copy / Paste / More toolbar of a text selection, drawn by the app.
 *
 * From Android 17 the floating toolbar of an {@link ActionMode} is drawn by the system, and on some
 * phones it is often missing although the app is told that it is shown. This class is an
 * {@link ActionMode} itself, so the selection code uses it like the system's one.
 */
@RequiresApi(api = Build.VERSION_CODES.M)
final class TextSelectionToolbar extends ActionMode {

    /** Gives the selection's place in the terminal view, including the handles below it. */
    interface SelectionBounds {
        void get(Rect outRect);
    }

    /** {@code setprop log.tag.NtOwnToolbar D} uses this toolbar on older Android versions too. */
    private static final String FORCE_TAG = "NtOwnToolbar";
    private static final int FIRST_SDK_WITH_SYSTEM_TOOLBAR = 37;
    /** How long {@link #DEFAULT_HIDE_DURATION} hides the toolbar, as in the system's toolbar. */
    private static final int DEFAULT_HIDE_MS = 2000;

    private final TerminalView mTerminalView;
    private final Callback mCallback;
    private final SelectionBounds mSelectionBounds;
    private final Menu mMenu;
    private final PopupWindow mWindow;
    private final LinearLayout mContent;
    private final Rect mBounds = new Rect();
    private final int[] mLocation = new int[2];
    private final Runnable mShow = this::show;
    private int mX, mY;
    private boolean mFinished;

    static boolean isNeeded() {
        return Build.VERSION.SDK_INT >= FIRST_SDK_WITH_SYSTEM_TOOLBAR || Log.isLoggable(FORCE_TAG, Log.DEBUG);
    }

    /** Creates and shows the toolbar. Returns null if the callback does not want one. */
    static ActionMode start(TerminalView terminalView, Callback callback, SelectionBounds selectionBounds) {
        TextSelectionToolbar toolbar = new TextSelectionToolbar(terminalView, callback, selectionBounds);
        if (!callback.onCreateActionMode(toolbar, toolbar.mMenu)) return null;
        callback.onPrepareActionMode(toolbar, toolbar.mMenu);
        toolbar.addButtons();
        toolbar.show();
        return toolbar;
    }

    private TextSelectionToolbar(TerminalView terminalView, Callback callback, SelectionBounds selectionBounds) {
        mTerminalView = terminalView;
        mCallback = callback;
        mSelectionBounds = selectionBounds;
        Context context = terminalView.getContext();
        mMenu = new PopupMenu(context, terminalView).getMenu();

        mContent = new LinearLayout(context);
        mContent.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xFF2B2D33);
        background.setStroke(Math.max(1, dp(0.75f)), 0xFF4A4D55);
        background.setCornerRadius(dp(24));
        mContent.setBackground(background);
        mContent.setClipToOutline(true);

        mWindow = new PopupWindow(mContent, LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        // Same window type as the handles; added after them, so it is drawn above them.
        mWindow.setWindowLayoutType(WindowManager.LayoutParams.TYPE_APPLICATION_SUB_PANEL);
        mWindow.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
        mWindow.setSplitTouchEnabled(true);
        mWindow.setClippingEnabled(false);
        mWindow.setAnimationStyle(android.R.style.Animation_Dialog);
        // Without transitions dismiss() removes the content at once, so it can be shown again right away.
        mWindow.setEnterTransition(null);
        mWindow.setExitTransition(null);
    }

    private int dp(float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
            mTerminalView.getResources().getDisplayMetrics()));
    }

    private void addButtons() {
        for (int i = 0; i < mMenu.size(); i++) {
            final MenuItem item = mMenu.getItem(i);
            if (!item.isVisible() || !item.isEnabled()) continue;
            TextView button = new TextView(mTerminalView.getContext());
            button.setText(item.getTitle());
            button.setTextColor(Color.WHITE);
            button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            button.setGravity(Gravity.CENTER);
            button.setSingleLine(true);
            button.setMinHeight(dp(48));
            button.setMinWidth(dp(48));
            button.setPadding(dp(18), 0, dp(18), 0);
            button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), null, new ColorDrawable(Color.WHITE)));
            button.setOnClickListener(v -> {
                if (!mFinished) mCallback.onActionItemClicked(this, item);
            });
            mContent.addView(button);
        }
        mContent.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
    }

    private void show() {
        mTerminalView.removeCallbacks(mShow);
        if (mFinished || mTerminalView.getWindowToken() == null) return;
        if (mWindow.isShowing()) {
            updatePosition();
            return;
        }
        computePosition();
        mWindow.showAtLocation(mTerminalView, Gravity.NO_GRAVITY, mX, mY);
    }

    private void updatePosition() {
        int x = mX, y = mY;
        computePosition();
        if (x != mX || y != mY) mWindow.update(mX, mY, -1, -1);
    }

    /** Above the selection if there is room, else below its handles, always inside the terminal view. */
    private void computePosition() {
        int width = mContent.getMeasuredWidth(), height = mContent.getMeasuredHeight();
        int gap = dp(8);
        mSelectionBounds.get(mBounds);
        int x = mBounds.centerX() - width / 2;
        int y = mBounds.top - gap - height;
        if (y < 0) y = mBounds.bottom + gap;
        x = Math.max(gap, Math.min(x, mTerminalView.getWidth() - width - gap));
        y = Math.max(0, Math.min(y, mTerminalView.getHeight() - height));
        mTerminalView.getLocationInWindow(mLocation);
        mX = mLocation[0] + x;
        mY = mLocation[1] + y;
    }

    @Override
    public void hide(long duration) {
        if (mFinished) return;
        if (duration == 0) {
            show();
            return;
        }
        mTerminalView.removeCallbacks(mShow);
        mWindow.dismiss();
        mTerminalView.postDelayed(mShow, duration == DEFAULT_HIDE_DURATION ? DEFAULT_HIDE_MS : duration);
    }

    /** Called on every redraw of the terminal while text is selected, so it only follows the selection. */
    @Override
    public void invalidate() {
        invalidateContentRect();
    }

    @Override
    public void invalidateContentRect() {
        if (!mFinished && mWindow.isShowing()) updatePosition();
    }

    @Override
    public void finish() {
        if (mFinished) return;
        mFinished = true;
        mTerminalView.removeCallbacks(mShow);
        mWindow.dismiss();
        mCallback.onDestroyActionMode(this);
    }

    @Override
    public int getType() {
        return TYPE_FLOATING;
    }

    @Override
    public Menu getMenu() {
        return mMenu;
    }

    @Override
    public MenuInflater getMenuInflater() {
        return new MenuInflater(mTerminalView.getContext());
    }

    // A floating toolbar has no title, subtitle or custom view.
    @Override public void setTitle(CharSequence title) { }
    @Override public void setTitle(int resId) { }
    @Override public void setSubtitle(CharSequence subtitle) { }
    @Override public void setSubtitle(int resId) { }
    @Override public void setCustomView(View view) { }
    @Override public CharSequence getTitle() { return null; }
    @Override public CharSequence getSubtitle() { return null; }
    @Override public View getCustomView() { return null; }
}
