package com.photon.camera;

import android.content.Context;
import android.media.MediaActionSound;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** Teginish va tovush javobi. */
public final class Feedback {
    private final MediaActionSound sound = new MediaActionSound();
    private final Vibrator vib;
    public boolean enabled = true;

    public Feedback(Context c) {
        vib = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
        sound.load(MediaActionSound.SHUTTER_CLICK);
        sound.load(MediaActionSound.FOCUS_COMPLETE);
        sound.load(MediaActionSound.START_VIDEO_RECORDING);
        sound.load(MediaActionSound.STOP_VIDEO_RECORDING);
    }

    public void shutter() {
        if (enabled) sound.play(MediaActionSound.SHUTTER_CLICK);
        tap(18);
    }

    public void focus() { if (enabled) sound.play(MediaActionSound.FOCUS_COMPLETE); }
    public void recStart() { if (enabled) sound.play(MediaActionSound.START_VIDEO_RECORDING); tap(24); }
    public void recStop() { if (enabled) sound.play(MediaActionSound.STOP_VIDEO_RECORDING); tap(24); }
    public void tick() { tap(8); }

    private void tap(int ms) {
        if (vib == null || !vib.hasVibrator()) return;
        if (Build.VERSION.SDK_INT >= 26)
            vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        else vib.vibrate(ms);
    }

    public void release() { sound.release(); }
}
