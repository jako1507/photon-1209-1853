package com.photon.camera;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** Rejim karuseli — surish va bosish bilan, tanlangan nom oltin rangda. */
public class ModeStripView extends View {

    public interface Listener { void onMode(int index); }

    private String[] labels = {"TUN", "PORTRET", "FOTO", "VIDEO", "PRO"};
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int index = 2;
    private float offset = 0f, lastX = 0f, velocity = 0f;
    private Listener listener;
    private boolean dragging = false;
    private int accent = Color.parseColor("#C9CFD6");

    public ModeStripView(Context c, AttributeSet a) {
        super(c, a);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setFakeBoldText(true);
        dot.setColor(accent);
    }

    public void setLabels(String[] l) { labels = l; invalidate(); }
    public void setListener(Listener l) { listener = l; }
    public int getIndex() { return index; }

    public void setIndex(int i, boolean notify) {
        index = Math.max(0, Math.min(labels.length - 1, i));
        offset = 0;
        invalidate();
        if (notify && listener != null) listener.onMode(index);
    }

    private float step() { return 96 * getResources().getDisplayMetrics().density; }

    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f + offset, cy = getHeight() / 2f;
        for (int i = 0; i < labels.length; i++) {
            float x = cx + (i - index) * step();
            if (x < -step() || x > getWidth() + step()) continue;
            boolean on = i == index && Math.abs(offset) < step() / 2f;
            txt.setTextSize(11 * d);
            txt.setColor(on ? accent : Color.parseColor("#98A1AA"));
            txt.setLetterSpacing(0.12f);
            c.drawText(labels[i], x, cy + 4 * d, txt);
        }
        c.drawCircle(getWidth() / 2f, getHeight() - 3 * d, 2.2f * d, dot);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                lastX = e.getX(); dragging = true; velocity = 0; return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    float dx = e.getX() - lastX;
                    lastX = e.getX();
                    offset += dx;
                    velocity = dx;
                    while (offset > step() / 2f && index > 0) { index--; offset -= step(); }
                    while (offset < -step() / 2f && index < labels.length - 1) { index++; offset += step(); }
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                if (Math.abs(offset) < 6 && e.getAction() == MotionEvent.ACTION_UP) {
                    float rel = e.getX() - getWidth() / 2f;
                    int tap = index + Math.round(rel / step());
                    if (tap != index && tap >= 0 && tap < labels.length) index = tap;
                }
                offset = 0;
                invalidate();
                if (listener != null) listener.onMode(index);
                performClick();
                return true;
        }
        return true;
    }

    @Override public boolean performClick() { return super.performClick(); }
}
