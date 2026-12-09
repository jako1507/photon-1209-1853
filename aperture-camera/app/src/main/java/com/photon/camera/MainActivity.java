package com.photon.camera;

import android.Manifest;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Size;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.ImageCapture;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity
        implements CameraController.Callback, SensorEventListener {

    private PreviewView preview;
    private GridOverlayView gridOverlay;
    private FocusView focusView;
    private ShutterView shutter;
    private ModeStripView modeStrip;
    private ZoomBarView zoomBar;
    private ImageView thumb;
    private ImageButton btnFlash, btnLive, btnChevron, btnFlip;
    private TextView recTimer, countdown;
    private LinearLayout extraRow, proRow;
    private View maskTop, maskBot, flashFx;
    private Button xFlash, xTimer, xAspect, xStyle, xGrid, xPro;

    private CameraController cam;
    private Prefs prefs;
    private Feedback feedback;
    private SensorManager sensors;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private int timerSec = 0, timerLeft = 0;
    private boolean audioGranted = false, busy = false;
    private long recStart = 0;
    private Uri lastUri;

    private static final int[] ISO_STEPS = {50, 100, 200, 400, 800, 1600, 3200};
    private static final long[] SH_STEPS = {250_000L, 1_000_000L, 4_000_000L, 8_333_333L,
            16_666_666L, 33_333_333L, 125_000_000L, 250_000_000L, 1_000_000_000L};
    private static final String[] SH_LABELS = {"1/4000", "1/1000", "1/250", "1/120",
            "1/60", "1/30", "1/8", "1/4", "1s"};

    private final ActivityResultLauncher<String[]> perms = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean c = result.get(Manifest.permission.CAMERA);
                Boolean a = result.get(Manifest.permission.RECORD_AUDIO);
                audioGranted = a != null && a;
                if (c != null && c) startCamera();
                else { toast(getString(R.string.perm_camera)); finish(); }
            });

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_main);

        prefs = new Prefs(this);
        feedback = new Feedback(this);
        sensors = (SensorManager) getSystemService(SENSOR_SERVICE);

        preview = findViewById(R.id.preview);
        gridOverlay = findViewById(R.id.gridOverlay);
        focusView = findViewById(R.id.focusView);
        shutter = findViewById(R.id.shutter);
        modeStrip = findViewById(R.id.modeStrip);
        zoomBar = findViewById(R.id.zoomBar);
        thumb = findViewById(R.id.thumb);
        btnFlash = findViewById(R.id.btnFlash);
        btnLive = findViewById(R.id.btnLive);
        btnChevron = findViewById(R.id.btnChevron);
        btnFlip = findViewById(R.id.btnFlip);
        recTimer = findViewById(R.id.recTimer);
        countdown = findViewById(R.id.countdown);
        extraRow = findViewById(R.id.extraRow);
        proRow = findViewById(R.id.proRow);
        maskTop = findViewById(R.id.maskTop);
        maskBot = findViewById(R.id.maskBot);
        flashFx = findViewById(R.id.flashFx);
        xFlash = findViewById(R.id.xFlash);
        xTimer = findViewById(R.id.xTimer);
        xAspect = findViewById(R.id.xAspect);
        xStyle = findViewById(R.id.xStyle);
        xGrid = findViewById(R.id.xGrid);
        xPro = findViewById(R.id.xPro);

        cam = new CameraController(this, preview, this);
        cam.mode = prefs.getInt(Prefs.MODE, prefs.getInt(Prefs.DEFAULT_MODE, 2));
        cam.aspect = prefs.getInt(Prefs.ASPECT, 0);
        cam.style = prefs.getInt(Prefs.STYLE, 0);
        cam.mirrorFront = prefs.getBool(Prefs.MIRROR, true);
        cam.stamp = prefs.getBool(Prefs.STAMP, false);
        cam.iso = prefs.getInt(Prefs.ISO, 200);
        cam.wb = prefs.getInt(Prefs.WB, 5200);
        cam.shutterNs = SH_STEPS[Math.max(0, Math.min(8, prefs.getInt(Prefs.SHUTTER, 3)))];
        timerSec = prefs.getInt(Prefs.TIMER, 0);
        gridOverlay.showGrid = prefs.getBool(Prefs.GRID, true);
        gridOverlay.showLevel = prefs.getBool(Prefs.LEVEL, false);

        modeStrip.setIndex(cam.mode, false);
        shutter.setVideo(cam.mode == 3);
        proRow.setVisibility(cam.mode == 4 ? View.VISIBLE : View.GONE);
        buildProRow();
        syncButtons();
        applyAspectMasks();

        modeStrip.setListener(i -> {
            cam.mode = i;
            prefs.put(Prefs.MODE, i);
            shutter.setVideo(i == 3);
            proRow.setVisibility(i == 4 ? View.VISIBLE : View.GONE);
            cam.proEnabled = i == 4;
            feedback.tick();
            cam.rebind(this);
            syncButtons();
        });

        zoomBar.setListener(r -> { cam.setZoom(r); feedback.tick(); });

        focusView.setListener(new FocusView.Listener() {
            @Override public void onTap(float x, float y) { cam.tapFocus(x, y); }
            @Override public void onExposure(float v) { cam.setExposure(v); }
        });

        shutter.setOnClickListener(v -> onShutter());
        btnFlip.setOnClickListener(v -> {
            cam.front = !cam.front;
            feedback.tick();
            cam.rebind(this);
        });
        btnFlash.setOnClickListener(v -> cycleFlash());
        btnLive.setOnClickListener(v -> {
            boolean on = !prefs.getBool(Prefs.LIVE, false);
            prefs.put(Prefs.LIVE, on);
            syncButtons();
            toast(on ? "Jonli kadr: 3 seriya" : "Jonli kadr o'chiq");
        });
        btnChevron.setOnClickListener(v ->
                extraRow.setVisibility(extraRow.getVisibility() == View.VISIBLE
                        ? View.GONE : View.VISIBLE));
        thumb.setOnClickListener(v -> startActivity(new Intent(this, GalleryActivity.class)));

        xFlash.setOnClickListener(v -> cycleFlash());
        xTimer.setOnClickListener(v -> {
            timerSec = timerSec == 0 ? 3 : (timerSec == 3 ? 10 : 0);
            prefs.put(Prefs.TIMER, timerSec);
            syncButtons();
        });
        xAspect.setOnClickListener(v -> {
            cam.aspect = (cam.aspect + 1) % 3;
            prefs.put(Prefs.ASPECT, cam.aspect);
            applyAspectMasks();
            syncButtons();
            cam.rebind(this);
        });
        xStyle.setOnClickListener(v -> {
            cam.style = (cam.style + 1) % Styles.NAMES.length;
            prefs.put(Prefs.STYLE, cam.style);
            syncButtons();
            toast("Uslub: " + Styles.NAMES[cam.style]);
        });
        xGrid.setOnClickListener(v -> {
            gridOverlay.showGrid = !gridOverlay.showGrid;
            prefs.put(Prefs.GRID, gridOverlay.showGrid);
            gridOverlay.invalidate();
            syncButtons();
        });
        xPro.setOnClickListener(v -> showProSheet());

        requestPermissions();
    }

    private void requestPermissions() {
        String[] list;
        if (Build.VERSION.SDK_INT >= 33)
            list = new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO,
                    Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO};
        else if (Build.VERSION.SDK_INT >= 29)
            list = new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO};
        else
            list = new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE};
        boolean all = true;
        for (String p : list)
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED)
                all = false;
        if (all) { audioGranted = true; startCamera(); }
        else perms.launch(list);
    }

    private void startCamera() { cam.start(this); refreshThumb(); }

    private void buildProRow() {
        proRow.removeAllViews();
        String[][] items = {{"ISO", String.valueOf(cam.iso)}, {"S", shLabel()},
                {"EV", "0.0"}, {"WB", cam.wb + "K"}, {"AF", "AUTO"}};
        for (String[] it : items) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setPadding(18, 6, 18, 6);
            TextView v = new TextView(this);
            v.setText(it[1]);
            v.setTextColor(ContextCompat.getColor(this, R.color.accent));
            v.setTextSize(12);
            TextView k = new TextView(this);
            k.setText(it[0]);
            k.setTextColor(0xFF8B939C);
            k.setTextSize(9);
            box.addView(v);
            box.addView(k);
            box.setOnClickListener(x -> showProSheet());
            proRow.addView(box, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
    }

    private String shLabel() {
        int i = prefs.getInt(Prefs.SHUTTER, 3);
        return SH_LABELS[Math.max(0, Math.min(SH_LABELS.length - 1, i))];
    }

    private void showProSheet() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(R.layout.sheet_pro);
        Window w = d.getWindow();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        final TextView li = d.findViewById(R.id.pIsoLabel);
        final TextView ls = d.findViewById(R.id.pShLabel);
        final TextView lw = d.findViewById(R.id.pWbLabel);
        final TextView le = d.findViewById(R.id.pEvLabel);
        final TextView lf = d.findViewById(R.id.pFcLabel);
        SeekBar si = d.findViewById(R.id.pIso);
        SeekBar ss = d.findViewById(R.id.pSh);
        SeekBar sw = d.findViewById(R.id.pWb);
        SeekBar se = d.findViewById(R.id.pEv);
        SeekBar sf = d.findViewById(R.id.pFc);
        si.setMax(ISO_STEPS.length - 1);
        si.setProgress(indexOfIso(cam.iso));
        ss.setMax(SH_STEPS.length - 1);
        ss.setProgress(prefs.getInt(Prefs.SHUTTER, 3));
        sw.setProgress((cam.wb - 2500) / 100);
        se.setMax(40);
        se.setProgress(20 + prefs.getInt(Prefs.EV, 0));
        si.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                cam.iso = ISO_STEPS[p];
                prefs.put(Prefs.ISO, cam.iso);
                li.setText("ISO " + cam.iso);
            }
        });
        ss.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                cam.shutterNs = SH_STEPS[p];
                prefs.put(Prefs.SHUTTER, p);
                ls.setText("Shutter " + SH_LABELS[p]);
            }
        });
        sw.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                cam.wb = 2500 + p * 100;
                prefs.put(Prefs.WB, cam.wb);
                lw.setText("WB " + cam.wb + "K");
            }
        });
        se.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                int ev = p - 20;
                prefs.put(Prefs.EV, ev);
                cam.setExposure(ev / 20f);
                le.setText(String.format(Locale.US, "EV %.1f", ev / 10f));
            }
        });
        sf.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                cam.focusDiopter = p / 10f;
                lf.setText(p == 0 ? "Focus AF" : String.format(Locale.US, "Focus %.1f dpt", p / 10f));
            }
        });
        d.findViewById(R.id.pReset).setOnClickListener(v -> {
            cam.iso = 200; cam.wb = 5200; cam.shutterNs = SH_STEPS[3]; cam.focusDiopter = 0;
            prefs.put(Prefs.ISO, 200); prefs.put(Prefs.WB, 5200); prefs.put(Prefs.SHUTTER, 3);
            d.dismiss();
            cam.rebind(this);
            buildProRow();
        });
        d.findViewById(R.id.pClose).setOnClickListener(v -> {
            d.dismiss();
            cam.proEnabled = cam.mode == 4;
            cam.rebind(this);
            buildProRow();
        });
        d.show();
    }

    private int indexOfIso(int iso) {
        for (int i = 0; i < ISO_STEPS.length; i++) if (ISO_STEPS[i] == iso) return i;
        return 2;
    }

    private abstract static class SimpleSeek implements SeekBar.OnSeekBarChangeListener {
        @Override public void onStartTrackingTouch(SeekBar s) { }
        @Override public void onStopTrackingTouch(SeekBar s) { }
    }

    private void cycleFlash() {
        cam.flash = cam.flash == ImageCapture.FLASH_MODE_OFF ? ImageCapture.FLASH_MODE_ON
                : (cam.flash == ImageCapture.FLASH_MODE_ON ? ImageCapture.FLASH_MODE_AUTO
                : ImageCapture.FLASH_MODE_OFF);
        prefs.put(Prefs.FLASH, cam.flash);
        syncButtons();
        feedback.tick();
        cam.rebind(this);
    }

    private void syncButtons() {
        btnFlash.setImageResource(cam.flash == ImageCapture.FLASH_MODE_ON ? R.drawable.ic_flash_on
                : cam.flash == ImageCapture.FLASH_MODE_AUTO ? R.drawable.ic_flash_auto
                : R.drawable.ic_flash_off);
        btnFlash.setAlpha(cam.flash == ImageCapture.FLASH_MODE_OFF ? 0.75f : 1f);
        btnLive.setAlpha(prefs.getBool(Prefs.LIVE, false) ? 1f : 0.6f);
        xFlash.setText(cam.flash == ImageCapture.FLASH_MODE_ON ? "ON"
                : cam.flash == ImageCapture.FLASH_MODE_AUTO ? "AUTO" : "OFF");
        xTimer.setText(timerSec == 0 ? "0s" : timerSec + "s");
        xAspect.setText(cam.aspect == 0 ? "4:3" : cam.aspect == 1 ? "16:9" : "1:1");
        xStyle.setText(Styles.NAMES[cam.style].toUpperCase(Locale.US));
        xGrid.setAlpha(gridOverlay.showGrid ? 1f : 0.5f);
        int accent = ContextCompat.getColor(this, R.color.accent);
        int muted = ContextCompat.getColor(this, R.color.muted);
        xFlash.setTextColor(cam.flash == ImageCapture.FLASH_MODE_OFF ? muted : accent);
        xTimer.setTextColor(timerSec == 0 ? muted : accent);
        xGrid.setTextColor(gridOverlay.showGrid ? accent : muted);
        xPro.setTextColor(cam.mode == 4 ? accent : muted);
    }

    private void applyAspectMasks() {
        preview.post(() -> {
            int h = preview.getHeight(), w = preview.getWidth();
            int target = cam.aspect == 1 ? (int) (w * 16f / 9f)
                    : cam.aspect == 2 ? w : (int) (w * 4f / 3f);
            int bar = Math.max(0, (h - target) / 2);
            ViewGroup.LayoutParams a = maskTop.getLayoutParams();
            a.height = bar; maskTop.setLayoutParams(a);
            ViewGroup.LayoutParams b = maskBot.getLayoutParams();
            b.height = bar; maskBot.setLayoutParams(b);
        });
    }

    private void onShutter() {
        if (cam.mode == 3) { toggleVideo(); return; }
        if (busy) return;
        if (timerSec > 0) { runTimer(timerSec); return; }
        doCapture();
    }

    private void runTimer(int sec) {
        timerLeft = sec;
        countdown.setVisibility(View.VISIBLE);
        countdown.setText(String.valueOf(timerLeft));
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                timerLeft--;
                if (timerLeft <= 0) {
                    countdown.setVisibility(View.GONE);
                    doCapture();
                } else {
                    countdown.setText(String.valueOf(timerLeft));
                    feedback.tick();
                    ui.postDelayed(this, 1000);
                }
            }
        }, 1000);
    }

    private void doCapture() {
        busy = true;
        feedback.shutter();
        flashFx.setAlpha(0.85f);
        flashFx.animate().alpha(0f).setDuration(320).start();
        cam.capture();
        if (prefs.getBool(Prefs.LIVE, false)) {
            ui.postDelayed(() -> cam.capture(), 260);
            ui.postDelayed(() -> cam.capture(), 520);
        }
        ui.postDelayed(() -> busy = false, 700);
    }

    private void toggleVideo() {
        if (cam.isRecording()) {
            cam.stopVideo();
            feedback.recStop();
            shutter.recording = false;
            shutter.invalidate();
            recTimer.setVisibility(View.GONE);
            ui.removeCallbacks(recTick);
        } else {
            cam.startVideo(audioGranted);
            feedback.recStart();
            shutter.recording = true;
            shutter.invalidate();
            recStart = System.currentTimeMillis();
            recTimer.setVisibility(View.VISIBLE);
            ui.post(recTick);
        }
    }

    private final Runnable recTick = new Runnable() {
        @Override public void run() {
            recTimer.setText(Media.duration(System.currentTimeMillis() - recStart));
            ui.postDelayed(this, 500);
        }
    };

    private void refreshThumb() {
        if (lastUri == null) return;
        try {
            Bitmap b = getContentResolver().loadThumbnail(lastUri, new Size(160, 160), null);
            thumb.setImageBitmap(b);
        } catch (Throwable ignored) {
            thumb.setImageURI(lastUri);
        }
    }

    @Override public void onReady(List<Float> zooms, boolean manual, int isoMax, long shutterMax) {
        zoomBar.setRatios(zooms, 1f);
        if (cam.mode == 4 && !manual)
            toast("Bu qurilma qo'lda sensor boshqaruvini qo'llamaydi — EV/WB ishlaydi");
    }

    @Override public void onPhoto(Uri uri) {
        lastUri = uri;
        refreshThumb();
        toast("Saqlandi");
    }

    @Override public void onVideo(Uri uri, long durationMs) {
        lastUri = uri;
        refreshThumb();
        toast("Video saqlandi · " + Media.duration(durationMs));
    }

    @Override public void onError(String message) { ui.post(() -> toast(message)); }
    @Override public void onFocusDone() { feedback.focus(); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_VOLUME_DOWN || code == KeyEvent.KEYCODE_VOLUME_UP) {
            onShutter();
            return true;
        }
        return super.onKeyDown(code, e);
    }

    @Override protected void onResume() {
        super.onResume();
        if (sensors != null) {
            Sensor a = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (a != null) sensors.registerListener(this, a, SensorManager.SENSOR_DELAY_UI);
        }
        refreshThumb();
    }

    @Override protected void onPause() {
        super.onPause();
        if (sensors != null) sensors.unregisterListener(this);
    }

    @Override protected void onDestroy() {
        cam.release();
        feedback.release();
        super.onDestroy();
    }

    @Override public void onSensorChanged(SensorEvent e) {
        float x = e.values[0], y = e.values[1];
        float roll = (float) Math.toDegrees(Math.atan2(x, y));
        gridOverlay.setRoll(roll);
    }

    @Override public void onAccuracyChanged(Sensor s, int a) { }
}
