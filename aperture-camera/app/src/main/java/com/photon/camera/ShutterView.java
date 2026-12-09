package com.photon.camera;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** Oq halqali tugma; video rejimida qizil kvadratga aylanadi. */
public class ShutterView extends View {
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    public boolean video = false, recording = false, pressed = false;
    private float morph = 0f;

    public ShutterView(Context c, AttributeSet a) {
        super(c, a);
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(Color.WHITE);
        setClickable(true);
    }

    public void setVideo(boolean v) { video = v; recording = false; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f;
        float scale = pressed ? 0.92f : 1f;
        float rad = Math.min(w, h) / 2f * scale;
        ring.setStrokeWidth(dp(3.5f));
        ring.setAlpha(recording ? 160 : 255);
        c.drawCircle(cx, cy, rad - dp(2), ring);

        morph += ((video ? 1f : 0f) - morph) * 0.35f;
        float inner = rad - dp(8);
        if (recording) {
            float s = dp(14);
            fill.setColor(Color.parseColor("#D0453B"));
            r.set(cx - s, cy - s, cx + s, cy + s);
            c.drawRoundRect(r, dp(5), dp(5), fill);
        } else if (morph > 0.5f) {
            fill.setColor(Color.parseColor("#D0453B"));
            c.drawCircle(cx, cy, inner * 0.72f, fill);
        } else {
            fill.setColor(Color.WHITE);
            c.drawCircle(cx, cy, inner, fill);
        }
        if (Math.abs(morph - (video ? 1f : 0f)) > 0.01f) invalidate();
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN: pressed = true; invalidate(); break;
            case MotionEvent.ACTION_UP:
                pressed = false; invalidate(); performClick(); break;
            case MotionEvent.ACTION_CANCEL: pressed = false; invalidate(); break;
        }
        return true;
    }

    @Override public boolean performClick() { return super.performClick(); }
}
