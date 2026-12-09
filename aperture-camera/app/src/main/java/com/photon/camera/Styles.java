package com.photon.camera;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;

/** Fotografik uslublar — suratga olinganda qo'llanadi. */
public final class Styles {
    public static final String[] NAMES = {"Standart", "Boy", "Sovuq", "Iliq", "Monoxrom", "Vintage"};

    public static Bitmap apply(Bitmap src, int style) {
        if (style <= 0 || style >= NAMES.length) return src;
        ColorMatrix m = new ColorMatrix();
        switch (style) {
            case 1: m.setSaturation(1.35f); contrast(m, 1.12f); break;
            case 2: m.setSaturation(0.9f); tint(m, 0.94f, 1.0f, 1.12f); break;
            case 3: m.setSaturation(1.05f); tint(m, 1.12f, 1.02f, 0.92f); break;
            case 4: m.setSaturation(0f); contrast(m, 1.15f); break;
            case 5: m.setSaturation(0.65f); tint(m, 1.14f, 1.04f, 0.86f); contrast(m, 0.94f); break;
            default: return src;
        }
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColorFilter(new ColorMatrixColorFilter(m));
        c.drawBitmap(src, 0, 0, p);
        return out;
    }

    private static void contrast(ColorMatrix m, float k) {
        float t = (1f - k) * 128f;
        m.postConcat(new ColorMatrix(new float[]{
                k, 0, 0, 0, t, 0, k, 0, 0, t, 0, 0, k, 0, t, 0, 0, 0, 1, 0}));
    }

    private static void tint(ColorMatrix m, float r, float g, float b) {
        m.postConcat(new ColorMatrix(new float[]{
                r, 0, 0, 0, 0, 0, g, 0, 0, 0, 0, 0, b, 0, 0, 0, 0, 0, 1, 0}));
    }
}
