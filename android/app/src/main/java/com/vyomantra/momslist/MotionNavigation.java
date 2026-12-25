package com.vyomantra.momslist;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;

/** One indicator, drawn behind the buttons; its position is independent of page rebuilds. */
final class MotionNavigation extends LinearLayout {
    private final ShoppingUi ui;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private Button selected;
    private ValueAnimator travel;
    private float center = Float.NaN, top, destination = Float.NaN, stretch;
    private boolean animateNext;

    MotionNavigation(ShoppingUi context) {
        super(context);
        ui = context;
        setOrientation(HORIZONTAL);
        setGravity(android.view.Gravity.CENTER);
    }

    void select(Button button, boolean animate) {
        if(button==null)return;
        if(selected==button && !animate && ui.motion() && !Float.isNaN(destination))return;
        selected = button;
        animateNext = animate && ui.motion() && isShown();
        if (button.isLaidOut() && getWidth() > 0) moveToSelection(animateNext);
        else requestLayout();
    }

    private void moveToSelection(boolean animate) {
        if (selected == null || selected.getWidth() == 0) return;
        float target = (selected.getLeft() + selected.getRight()) / 2f;
        top = selected.getTop() + selected.getPaddingTop();
        if (target == destination && animate && ui.motion()) return;
        if (travel != null) travel.cancel();
        destination = target;
        if (!animate || !ui.motion() || Float.isNaN(center) || Math.abs(center - target) < 1f) {
            center = target;
            stretch = 0;
            invalidate();
            return;
        }
        float start = center;
        float distance = Math.abs(target - start);
        travel = ValueAnimator.ofFloat(0f, 1f);
        travel.setDuration(distance > ui.dp(120) ? 370 : 310);
        travel.setInterpolator(new PathInterpolator(.22f, .8f, .2f, 1f));
        travel.addUpdateListener(animation -> {
            float fraction = (float) animation.getAnimatedValue();
            center = start + (target - start) * fraction;
            stretch = ui.dp(14) * (float) Math.sin(Math.PI * fraction);
            invalidate();
        });
        travel.start();
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (selected == null) return;
        // Any relayout (rotation, keyboard, font scale) tracks the actual button bounds.
        float target = (selected.getLeft() + selected.getRight()) / 2f;
        top = selected.getTop() + selected.getPaddingTop();
        if (target != destination || !ui.motion()) moveToSelection(animateNext);
        animateNext = false;
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        if (selected != null && !Float.isNaN(center)) {
            float width = Math.min(ui.dp(52), selected.getWidth()) / 2f;
            float height = ui.dp(32);
            paint.setColor(ui.SUN);
            bounds.set(center - width - stretch / 2, top, center + width + stretch / 2, top + height);
            canvas.drawRoundRect(bounds, ui.dp(17), ui.dp(17), paint);
        }
        super.dispatchDraw(canvas);
    }

    // Instrumentation reads actual animated geometry, not just the selected flag.
    float indicatorCenter() { return center; }
    float indicatorTarget() { return destination; }

    @Override protected void onDetachedFromWindow() {
        if (travel != null) travel.cancel();
        center = destination;
        stretch = 0;
        super.onDetachedFromWindow();
    }
}
