package com.photon.camera;

import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.media.MediaScannerConnection;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** MediaStore saqlash — Android 10+ scoped storage, eski versiyalar uchun fayl yo'li. */
public final class Media {
    public static final String FOLDER = "Photon";

    public static String stamp(String prefix, String ext) {
        return prefix + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ext;
    }

    public static Uri saveJpeg(Context c, Bitmap bmp, String name) throws Exception {
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + FOLDER);
            cv.put(MediaStore.Images.Media.IS_PENDING, 1);
            Uri uri = c.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new IllegalStateException("MediaStore rad etdi");
            OutputStream os = c.getContentResolver().openOutputStream(uri);
            if (os == null) throw new IllegalStateException("Oqim ochilmadi");
            bmp.compress(Bitmap.CompressFormat.JPEG, 95, os);
            os.flush(); os.close();
            cv.clear();
            cv.put(MediaStore.Images.Media.IS_PENDING, 0);
            c.getContentResolver().update(uri, cv, null, null);
            return uri;
        }
        File dir = new File(Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_PICTURES), FOLDER);
        dir.mkdirs();
        File f = new File(dir, name);
        FileOutputStream os = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.JPEG, 95, os);
        os.flush(); os.close();
        MediaScannerConnection.scanFile(c, new String[]{f.getAbsolutePath()},
                new String[]{"image/jpeg"}, null);
        return Uri.fromFile(f);
    }

    public static ContentValues videoValues(String name) {
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.Video.Media.DISPLAY_NAME, name);
        cv.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        if (Build.VERSION.SDK_INT >= 29)
            cv.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/" + FOLDER);
        return cv;
    }

    public static File legacyVideoFile(String name) {
        File dir = new File(Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_MOVIES), FOLDER);
        dir.mkdirs();
        return new File(dir, name);
    }

    public static void scan(Context c, File f) {
        MediaScannerConnection.scanFile(c, new String[]{f.getAbsolutePath()},
                new String[]{"video/mp4"}, null);
    }

    public static String duration(long ms) {
        long s = ms / 1000;
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }
}
