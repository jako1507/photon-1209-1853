package com.photon.camera;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** iPhone uslubidagi fokus kvadrati + quyoshcha ekspozitsiya slayderi. */
public class FocusView extends View {

    public interface Listener {
        void onTap(float x, float y);
        void onExposure(float value);
    }

    private final Paint box = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sun = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Listener listener;
    private float cx = -1, cy = -1, size = 0, alpha = 0f;
    private float sunY = 0, sunValue = 0f;
    private boolean sunVisible = false, dragging = false;
    private ValueAnimator anim;
    private int accent = Color.parseColor("#C9CFD6");

    public FocusView(Context c, AttributeSet a) {
        super(c, a);
        box.setStyle(Paint.Style.STROKE);
        box.setStrokeWidth(2f);
        box.setColor(accent);
        sun.setStyle(Paint.Style.STROKE);
        sun.setStrokeWidth(2f);
        sun.setColor(accent);
    }

    public void setListener(Listener l) { listener = l; }

    public void focusAt(float x, float y) {
        cx = x; cy = y;
        sunY = y; sunValue = 0f; sunVisible = true;
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1500);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                float f = (float) a.getAnimatedValue();
                size = dp(78) * (1f + 0.5f * Math.max(0f, 1f - f * 4f));
                alpha = f < 0.15f ? f / 0.15f : (f > 0.85f ? (1f - f) / 0.15f : 1f);
                invalidate();
            }
        });
        anim.start();
        if (listener != null) listener.onTap(x, y);
    }

    public void hideSun() { sunVisible = false; invalidate(); }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    @Override protected void onDraw(Canvas c) {
        if (cx < 0 || alpha <= 0.01f) { if (sunVisible) drawSun(c); return; }
        box.setAlpha((int) (255 * alpha));
        float h = size / 2f;
        c.drawRect(cx - h, cy - h, cx + h, cy + h, box);
        float t = dp(7);
        c.drawLine(cx, cy - h, cx, cy - h + t, box);
        c.drawLine(cx, cy + h, cx, cy + h - t, box);
        c.drawLine(cx - h, cy, cx - h + t, cy, box);
        c.drawLine(cx + h, cy, cx + h - t, cy, box);
        if (sunVisible) drawSun(c);
    }

    private void drawSun(Canvas c) {
        float x = cx + dp(58), top = cy - dp(66), bot = cy + dp(66);
        sun.setAlpha(190);
        c.drawLine(x, top, x, bot, sun);
        sun.setAlpha(255);
        float ky = sunY;
        c.drawCircle(x, ky, dp(9), sun);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            float r1 = dp(12), r2 = dp(16);
            c.drawLine(x + (float) Math.cos(a) * r1, ky + (float) Math.sin(a) * r1,
                    x + (float) Math.cos(a) * r2, ky + (float) Math.sin(a) * r2, sun);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            if (sunVisible && Math.abs(x - (cx + dp(58))) < dp(30) && Math.abs(y - cy) < dp(80)) {
                dragging = true;
            } else {
                focusAt(x, y);
                return true;
            }
        }
        if (dragging) {
            float top = cy - dp(66), bot = cy + dp(66);
            sunY = Math.max(top, Math.min(bot, y));
            sunValue = (cy - sunY) / dp(66);
            if (listener != null) listener.onExposure(sunValue);
            invalidate();
            if (e.getAction() == MotionEvent.ACTION_UP) dragging = false;
        }
        return true;
    }
}
