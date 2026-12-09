package com.photon.camera;

import android.content.Context;
import android.content.SharedPreferences;

/** Sozlamalar — qurilmada saqlanadi. */
public final class Prefs {
    private final SharedPreferences p;

    public Prefs(Context c) { p = c.getSharedPreferences("aperture", Context.MODE_PRIVATE); }

    public int getInt(String k, int d) { return p.getInt(k, d); }
    public boolean getBool(String k, boolean d) { return p.getBoolean(k, d); }
    public float getFloat(String k, float d) { return p.getFloat(k, d); }
    public void put(String k, int v) { p.edit().putInt(k, v).apply(); }
    public void put(String k, boolean v) { p.edit().putBoolean(k, v).apply(); }
    public void put(String k, float v) { p.edit().putFloat(k, v).apply(); }

    public static final String MODE = "mode", ASPECT = "aspect", GRID = "grid",
            MIRROR = "mirror", STAMP = "stamp", LIVE = "live", STYLE = "style",
            TIMER = "timer", FLASH = "flash", LEVEL = "level", AUDIO = "audio",
            ISO = "iso", SHUTTER = "shutter", WB = "wb", EV = "ev", FOCUS = "focus",
            DEFAULT_MODE = "defaultMode", RES = "res";
}
