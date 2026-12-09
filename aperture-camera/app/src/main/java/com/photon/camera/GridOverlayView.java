package com.photon.camera;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Uchdan-bir to'r + gorizontal daraja chizig'i. */
public class GridOverlayView extends View {
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lev = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint levOk = new Paint(Paint.ANTI_ALIAS_FLAG);
    public boolean showGrid = true;
    public boolean showLevel = false;
    private float roll = 0f;

    public GridOverlayView(Context c, AttributeSet a) {
        super(c, a);
        line.setColor(Color.argb(70, 255, 255, 255));
        line.setStrokeWidth(1f);
        lev.setColor(Color.argb(150, 255, 255, 255));
        lev.setStrokeWidth(2f);
        levOk.setColor(Color.parseColor("#C9CFD6"));
        levOk.setStrokeWidth(3f);
    }

    public void setRoll(float deg) { roll = deg; if (showLevel) invalidate(); }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (showGrid) {
            for (int i = 1; i < 3; i++) {
                c.drawLine(w * i / 3f, 0, w * i / 3f, h, line);
                c.drawLine(0, h * i / 3f, w, h * i / 3f, line);
            }
        }
        if (showLevel) {
            boolean flat = Math.abs(roll) < 1.2f;
            Paint p = flat ? levOk : lev;
            c.save();
            c.rotate(flat ? 0 : roll, w / 2f, h / 2f);
            float len = flat ? w * 0.34f : w * 0.16f;
            c.drawLine(w / 2f - len, h / 2f, w / 2f - 14, h / 2f, p);
            c.drawLine(w / 2f + 14, h / 2f, w / 2f + len, h / 2f, p);
            c.restore();
            c.drawLine(w / 2f - 10, h / 2f, w / 2f + 10, h / 2f, levOk);
        }
    }
}
