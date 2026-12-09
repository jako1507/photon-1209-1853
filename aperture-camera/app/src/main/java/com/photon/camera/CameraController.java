package com.photon.camera;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CaptureRequest;
import android.net.Uri;
import android.provider.MediaStore;
import android.util.Range;
import android.util.Size;
import android.view.Surface;

import androidx.annotation.NonNull;
import androidx.camera.camera2.interop.Camera2CameraInfo;
import androidx.camera.camera2.interop.Camera2Interop;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ExposureState;
import androidx.camera.core.FocusMeteringAction;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.MeteringPoint;
import androidx.camera.core.MeteringPointFactory;
import androidx.camera.core.Preview;
import androidx.camera.core.ZoomState;
import androidx.camera.core.resolutionselector.AspectRatioStrategy;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.extensions.ExtensionMode;
import androidx.camera.extensions.ExtensionsManager;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.FileOutputOptions;
import androidx.camera.video.MediaStoreOutputOptions;
import androidx.camera.video.Quality;
import androidx.camera.video.QualitySelector;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;

import com.google.common.util.concurrent.ListenableFuture;

import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** CameraX dvigateli: preview, surat, video, zoom, fokus, PRO. */
public class CameraController {

    public interface Callback {
        void onReady(List<Float> zooms, boolean manualSensor, int isoMax, long shutterMax);
        void onPhoto(Uri uri);
        void onVideo(Uri uri, long durationMs);
        void onError(String message);
        void onFocusDone();
    }

    private final Context ctx;
    private final PreviewView previewView;
    private final Callback cb;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private ProcessCameraProvider provider;
    private Camera camera;
    private ImageCapture imageCapture;
    private VideoCapture<Recorder> videoCapture;
    private Recording recording;
    private long recStart = 0;

    public boolean front = false;
    public int mode = 2;            // 0 tun, 1 portret, 2 foto, 3 video, 4 pro
    public int aspect = 0;          // 0=4:3, 1=16:9, 2=1:1
    public int flash = ImageCapture.FLASH_MODE_OFF;
    public int style = 0;
    public boolean mirrorFront = true, stamp = false;
    public boolean proEnabled = false;
    public int iso = 200, wb = 5200;
    public long shutterNs = 8_333_333L;
    public float focusDiopter = 0f;
    private boolean manualSensor = false;
    private int isoMax = 3200;
    private long shutterMax = 100_000_000L;

    public CameraController(Context c, PreviewView pv, Callback cb) {
        this.ctx = c.getApplicationContext();
        this.previewView = pv;
        this.cb = cb;
    }

    public void start(LifecycleOwner owner) {
        ListenableFuture<ProcessCameraProvider> f = ProcessCameraProvider.getInstance(ctx);
        f.addListener(() -> {
            try {
                provider = f.get();
                bind(owner);
            } catch (Exception e) { cb.onError("CameraX: " + e.getMessage()); }
        }, ContextCompat.getMainExecutor(ctx));
    }

    public void rebind(LifecycleOwner owner) { if (provider != null) bind(owner); }

    private int aspectRatio() {
        return aspect == 1 ? androidx.camera.core.AspectRatio.RATIO_16_9
                : androidx.camera.core.AspectRatio.RATIO_4_3;
    }

    private void bind(LifecycleOwner owner) {
        provider.unbindAll();

        Preview.Builder pb = new Preview.Builder().setTargetAspectRatio(aspectRatio());
        ImageCapture.Builder ib = new ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setTargetAspectRatio(aspectRatio())
                .setFlashMode(flash)
                .setTargetRotation(previewView.getDisplay() != null
                        ? previewView.getDisplay().getRotation() : Surface.ROTATION_0);

        if (proEnabled && mode == 4) applyPro(pb, ib);

        Preview preview = pb.build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());
        imageCapture = ib.build();

        CameraSelector selector = front ? CameraSelector.DEFAULT_FRONT_CAMERA
                : CameraSelector.DEFAULT_BACK_CAMERA;

        boolean useExtension = false;
        int ext = ExtensionMode.NONE;
        if (mode == 0) ext = ExtensionMode.NIGHT;
        else if (mode == 1) ext = ExtensionMode.BOKEH;
        if (ext != ExtensionMode.NONE && !front) {
            try {
                if (ExtensionsManager.isExtensionAvailable(provider, selector, ext)) {
                    selector = provider.getExtensionEnabledCameraSelector(selector, ext);
                    useExtension = true;
                } else if (mode == 1) {
                    cb.onError("Bu qurilma portret (bokeh) kengaytmasini qo'llamaydi — oddiy rejim.");
                }
            } catch (Throwable t) {
                cb.onError("Kengaytma mavjud emas: " + t.getClass().getSimpleName());
            }
        }

        try {
            if (mode == 3 && !useExtension) {
                Recorder recorder = new Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(Quality.FHD))
                        .setExecutor(io).build();
                videoCapture = VideoCapture.withOutput(recorder);
                camera = provider.bindToLifecycle(owner, selector, preview, videoCapture);
            } else {
                videoCapture = null;
                camera = provider.bindToLifecycle(owner, selector, preview, imageCapture);
            }
        } catch (Exception e) {
            cb.onError("Bog'lash xatosi: " + e.getMessage());
            return;
        }

        readCapabilities();
        List<Float> zooms = buildZoomList();
        cb.onReady(zooms, manualSensor, isoMax, shutterMax);
    }

    private void readCapabilities() {
        manualSensor = false;
        try {
            Camera2CameraInfo info = Camera2CameraInfo.from(camera.getCameraInfo());
            int[] caps = info.getCameraCharacteristic(
                    CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES);
            if (caps != null) for (int c : caps)
                if (c == CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR)
                    manualSensor = true;
            Range<Integer> ir = info.getCameraCharacteristic(
                    CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE);
            if (ir != null) isoMax = ir.getUpper();
            Range<Long> er = info.getCameraCharacteristic(
                    CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE);
            if (er != null) shutterMax = er.getUpper();
        } catch (Throwable ignored) { }
    }

    private List<Float> buildZoomList() {
        List<Float> out = new ArrayList<>();
        float min = 1f, max = 1f;
        try {
            ZoomState z = camera.getCameraInfo().getZoomState().getValue();
            if (z != null) { min = z.getMinZoomRatio(); max = z.getMaxZoomRatio(); }
        } catch (Throwable ignored) { }
        if (min < 0.95f) out.add(min);
        out.add(1f);
        if (max >= 2f) out.add(2f);
        if (max >= 3f) out.add(3f);
        if (max >= 5f) out.add(5f);
        return out;
    }

    private void applyPro(Preview.Builder pb, ImageCapture.Builder ib) {
        try {
            Camera2Interop.Extender<Preview> pe = new Camera2Interop.Extender<>(pb);
            Camera2Interop.Extender<ImageCapture> ie = new Camera2Interop.Extender<>(ib);
            if (manualSensor) {
                pe.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE,
                        CaptureRequest.CONTROL_AE_MODE_OFF);
                ie.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE,
                        CaptureRequest.CONTROL_AE_MODE_OFF);
                pe.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso);
                ie.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso);
                pe.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, shutterNs);
                ie.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, shutterNs);
            }
            float[] rggb = kelvinToGains(wb);
            android.hardware.camera2.params.RggbChannelVector v =
                    new android.hardware.camera2.params.RggbChannelVector(rggb[0], rggb[1], rggb[2], rggb[3]);
            pe.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_MODE,
                    CaptureRequest.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX);
            ie.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_MODE,
                    CaptureRequest.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX);
            pe.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_GAINS, v);
            ie.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_GAINS, v);
            if (focusDiopter > 0f) {
                pe.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE,
                        CaptureRequest.CONTROL_AF_MODE_OFF);
                ie.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE,
                        CaptureRequest.CONTROL_AF_MODE_OFF);
                pe.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, focusDiopter);
                ie.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, focusDiopter);
            }
        } catch (Throwable ignored) { }
    }

    private static float[] kelvinToGains(int k) {
        float t = (k - 2500f) / 5500f;
        float r = 2.2f - 1.1f * t;
        float b = 1.0f + 1.4f * t;
        return new float[]{r, 1.0f, 1.0f, b};
    }

    public void setZoom(float ratio) {
        if (camera != null) camera.getCameraControl().setZoomRatio(ratio);
    }

    public void setTorch(boolean on) {
        if (camera != null && camera.getCameraInfo().hasFlashUnit())
            camera.getCameraControl().enableTorch(on);
    }

    public void setExposure(float normalised) {
        if (camera == null) return;
        ExposureState st = camera.getCameraInfo().getExposureState();
        if (!st.isExposureCompensationSupported()) return;
        Range<Integer> r = st.getExposureCompensationRange();
        int idx = Math.round(normalised * Math.max(Math.abs(r.getLower()), r.getUpper()));
        idx = Math.max(r.getLower(), Math.min(r.getUpper(), idx));
        camera.getCameraControl().setExposureCompensationIndex(idx);
    }

    public void tapFocus(float x, float y) {
        if (camera == null) return;
        MeteringPointFactory f = previewView.getMeteringPointFactory();
        MeteringPoint p = f.createPoint(x, y);
        FocusMeteringAction a = new FocusMeteringAction.Builder(p,
                FocusMeteringAction.FLAG_AF | FocusMeteringAction.FLAG_AE
                        | FocusMeteringAction.FLAG_AWB)
                .setAutoCancelDuration(4, TimeUnit.SECONDS).build();
        ListenableFuture<?> fut = camera.getCameraControl().startFocusAndMetering(a);
        fut.addListener(() -> cb.onFocusDone(), ContextCompat.getMainExecutor(ctx));
    }

    public void capture() {
        if (imageCapture == null) { cb.onError("Surat rejimi faol emas"); return; }
        imageCapture.takePicture(io, new ImageCapture.OnImageCapturedCallback() {
            @Override public void onCaptureSuccess(@NonNull ImageProxy image) {
                try {
                    ByteBuffer buf = image.getPlanes()[0].getBuffer();
                    byte[] bytes = new byte[buf.remaining()];
                    buf.get(bytes);
                    int rot = image.getImageInfo().getRotationDegrees();
                    image.close();
                    Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    if (bmp == null) { cb.onError("Kadr dekodlanmadi"); return; }
                    bmp = transform(bmp, rot);
                    bmp = Styles.apply(bmp, style);
                    if (stamp) bmp = stamp(bmp);
                    Uri uri = Media.saveJpeg(ctx, bmp, Media.stamp("IMG_", ".jpg"));
                    bmp.recycle();
                    ContextCompat.getMainExecutor(ctx).execute(() -> cb.onPhoto(uri));
                } catch (Exception e) {
                    cb.onError("Saqlash: " + e.getMessage());
                }
            }

            @Override public void onError(@NonNull ImageCaptureException e) {
                cb.onError("Surat xatosi: " + e.getMessage());
            }
        });
    }

    private Bitmap transform(Bitmap src, int rotation) {
        Matrix m = new Matrix();
        if (rotation != 0) m.postRotate(rotation);
        if (front && mirrorFront) m.postScale(-1, 1);
        Bitmap out = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
        if (aspect == 2) {
            int s = Math.min(out.getWidth(), out.getHeight());
            int x = (out.getWidth() - s) / 2, y = (out.getHeight() - s) / 2;
            Bitmap sq = Bitmap.createBitmap(out, x, y, s, s);
            if (sq != out) out.recycle();
            out = sq;
        }
        if (out != src) src.recycle();
        return out;
    }

    private Bitmap stamp(Bitmap src) {
        Bitmap out = src.copy(Bitmap.Config.ARGB_8888, true);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xCCF2C14E);
        p.setTextSize(out.getWidth() * 0.028f);
        p.setTextAlign(Paint.Align.RIGHT);
        String s = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.US).format(new Date());
        c.drawText(s, out.getWidth() - out.getWidth() * 0.035f,
                out.getHeight() - out.getHeight() * 0.035f, p);
        if (out != src) src.recycle();
        return out;
    }

    public boolean isRecording() { return recording != null; }

    public void startVideo(boolean audio) {
        if (videoCapture == null) { cb.onError("Video rejimini tanlang"); return; }
        String name = Media.stamp("VID_", ".mp4");
        try {
            androidx.camera.video.PendingRecording pr;
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                MediaStoreOutputOptions opts = new MediaStoreOutputOptions.Builder(
                        ctx.getContentResolver(), MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                        .setContentValues(Media.videoValues(name)).build();
                pr = videoCapture.getOutput().prepareRecording(ctx, opts);
            } else {
                FileOutputOptions opts = new FileOutputOptions.Builder(
                        Media.legacyVideoFile(name)).build();
                pr = videoCapture.getOutput().prepareRecording(ctx, opts);
            }
            if (audio) pr = pr.withAudioEnabled();
            recStart = System.currentTimeMillis();
            recording = pr.start(ContextCompat.getMainExecutor(ctx), event -> {
                if (event instanceof VideoRecordEvent.Finalize) {
                    VideoRecordEvent.Finalize fin = (VideoRecordEvent.Finalize) event;
                    long dur = System.currentTimeMillis() - recStart;
                    recording = null;
                    if (fin.hasError()) {
                        cb.onError("Video xatosi: " + fin.getError());
                    } else {
                        Uri uri = fin.getOutputResults().getOutputUri();
                        if (android.os.Build.VERSION.SDK_INT < 29)
                            Media.scan(ctx, Media.legacyVideoFile(name));
                        cb.onVideo(uri, dur);
                    }
                }
            });
        } catch (SecurityException e) {
            cb.onError("Audio ruxsati yo'q — ovozsiz yozing");
        } catch (Exception e) {
            cb.onError("Video: " + e.getMessage());
        }
    }

    public void stopVideo() { if (recording != null) recording.stop(); }
    public void pauseVideo() { if (recording != null) recording.pause(); }
    public void resumeVideo() { if (recording != null) recording.resume(); }

    public void release() {
        stopVideo();
        io.shutdown();
    }
}
