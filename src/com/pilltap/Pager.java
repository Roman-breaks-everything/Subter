package com.pilltap;

import android.content.Context;
import android.view.*;
import android.widget.*;

/** Pages side by side that a finger can swipe. */
final class Pager extends HorizontalScrollView {
    interface Turn { void on(int page); }
    final LinearLayout row; private final Turn turn; private int page; private boolean flung;

    Pager(Context c, Turn turn) {
        super(c); this.turn = turn; row = new LinearLayout(c); addView(row, new LayoutParams(-2, -1));
        setHorizontalScrollBarEnabled(false); setOverScrollMode(OVER_SCROLL_NEVER); setFillViewport(true);
    }
    void add(View v) { row.addView(v, new LinearLayout.LayoutParams(1, -1)); }
    int page() { return page; }

    @Override protected void onMeasure(int w, int h) {
        for (int i = 0; i < row.getChildCount(); i++) row.getChildAt(i).getLayoutParams().width = MeasureSpec.getSize(w);
        super.onMeasure(w, h);
    }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); post(() -> scrollTo(page * getWidth(), 0)); }

    void go(int to, boolean smooth) {
        page = Math.max(0, Math.min(row.getChildCount() - 1, to)); turn.on(page);
        if (smooth) smoothScrollTo(page * getWidth(), 0); else scrollTo(page * getWidth(), 0);
    }
    @Override public void fling(int velocity) { flung = true; go(page + (velocity > 0 ? 1 : -1), true); }
    @Override public boolean onTouchEvent(MotionEvent e) {
        flung = false; boolean r = super.onTouchEvent(e);
        if (!flung && (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL))
            go(Math.round(getScrollX() / (float) Math.max(1, getWidth())), true);
        return r;
    }
}
