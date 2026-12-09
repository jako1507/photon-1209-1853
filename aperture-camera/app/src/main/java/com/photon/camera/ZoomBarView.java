package com.photon.camera;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** .5× / 1× / 2× pill'lari — qurilma qo'llaydiganlari bilan. */
public class ZoomBarView extends View {

    public interface Listener { void onZoom(float ratio); }

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final List<Float> ratios = new ArrayList<>();
    private final List<RectF> hits = new ArrayList<>();
    private int selected = 0;
    private Listener listener;
    private int accent = Color.parseColor("#C9CFD6");

    public ZoomBarView(Context c, AttributeSet a) {
        super(c, a);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setFakeBoldText(true);
    }

    public void setListener(Listener l) { listener = l; }

    public void setRatios(List<Float> list, float current) {
        ratios.clear();
        ratios.addAll(list);
        selected = 0;
        for (int i = 0; i < ratios.size(); i++)
            if (Math.abs(ratios.get(i) - current) < 0.05f) selected = i;
        invalidate();
    }

    private String label(float v) {
        if (v < 1f) return String.format(Locale.US, "%.1f", v).replace("0.", ".");
        if (v == Math.floor(v)) return String.valueOf((int) v);
        return String.format(Locale.US, "%.1f", v);
    }

    @Override protected void onDraw(Canvas c) {
        hits.clear();
        if (ratios.isEmpty()) return;
        float d = getResources().getDisplayMetrics().density;
        float base = 32 * d, gap = 8 * d;
        float total = 0;
        float[] ws = new float[ratios.size()];
        for (int i = 0; i < ratios.size(); i++) {
            ws[i] = i == selected ? base * 1.28f : base;
            total += ws[i] + gap;
        }
        total -= gap;
        float x = (getWidth() - total) / 2f, cy = getHeight() / 2f;
        for (int i = 0; i < ratios.size(); i++) {
            float w = ws[i], h = i == selected ? base * 1.28f : base;
            r.set(x, cy - h / 2f, x + w, cy + h / 2f);
            hits.add(new RectF(x - gap / 2, 0, x + w + gap / 2, getHeight()));
            bg.setColor(i == selected ? Color.argb(235, 20, 26, 32) : Color.argb(160, 14, 18, 23));
            c.drawRoundRect(r, h / 2f, h / 2f, bg);
            txt.setColor(i == selected ? accent : Color.parseColor("#DDE3E9"));
            txt.setTextSize((i == selected ? 12f : 11f) * d);
            String s = label(ratios.get(i)) + (i == selected ? "×" : "");
            c.drawText(s, x + w / 2f, cy + txt.getTextSize() / 3f, txt);
            x += w + gap;
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_DOWN) return true;
        for (int i = 0; i < hits.size(); i++) {
            if (hits.get(i).contains(e.getX(), e.getY())) {
                selected = i;
                invalidate();
                if (listener != null) listener.onZoom(ratios.get(i));
                return true;
            }
        }
        return true;
    }
}
