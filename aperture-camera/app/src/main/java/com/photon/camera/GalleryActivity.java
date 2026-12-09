package com.photon.camera;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Size;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Ilova saqlagan kadrlar galereyasi. */
public class GalleryActivity extends AppCompatActivity {

    private static class Item {
        Uri uri; String name; long date, duration; boolean video;
    }

    private final List<Item> items = new ArrayList<>();
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Adapter adapter;
    private TextView count, empty;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_gallery);
        findViewById(R.id.gBack).setOnClickListener(v -> finish());
        count = findViewById(R.id.gCount);
        empty = findViewById(R.id.gEmpty);
        RecyclerView list = findViewById(R.id.gList);
        list.setLayoutManager(new GridLayoutManager(this, 3));
        adapter = new Adapter();
        list.setAdapter(adapter);
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO}, 7);
        } else load();
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        load();
    }

    private void load() {
        io.execute(() -> {
            items.clear();
            query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false);
            query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true);
            items.sort((a, c) -> Long.compare(c.date, a.date));
            ui.post(() -> {
                adapter.notifyDataSetChanged();
                count.setText(items.size() + " ta");
                empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    private void query(Uri base, boolean video) {
        String[] proj = video
                ? new String[]{MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
                    MediaStore.Video.Media.DATE_ADDED, MediaStore.Video.Media.DURATION}
                : new String[]{MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME,
                    MediaStore.Images.Media.DATE_ADDED};
        String sel;
        String[] args;
        if (Build.VERSION.SDK_INT >= 29) {
            sel = (video ? MediaStore.Video.Media.RELATIVE_PATH : MediaStore.Images.Media.RELATIVE_PATH)
                    + " LIKE ?";
            args = new String[]{"%" + Media.FOLDER + "%"};
        } else {
            sel = (video ? MediaStore.Video.Media.DATA : MediaStore.Images.Media.DATA) + " LIKE ?";
            args = new String[]{"%" + Media.FOLDER + "%"};
        }
        try (Cursor c = getContentResolver().query(base, proj, sel, args,
                (video ? MediaStore.Video.Media.DATE_ADDED : MediaStore.Images.Media.DATE_ADDED) + " DESC")) {
            if (c == null) return;
            while (c.moveToNext()) {
                Item it = new Item();
                long id = c.getLong(0);
                it.uri = Uri.withAppendedPath(base, String.valueOf(id));
                it.name = c.getString(1);
                it.date = c.getLong(2);
                it.video = video;
                if (video) it.duration = c.getLong(3);
                items.add(it);
            }
        } catch (Throwable ignored) { }
    }

    private class Adapter extends RecyclerView.Adapter<Holder> {
        @Override public Holder onCreateViewHolder(ViewGroup p, int t) {
            return new Holder(LayoutInflater.from(p.getContext())
                    .inflate(R.layout.item_media, p, false));
        }

        @Override public void onBindViewHolder(Holder h, int pos) {
            Item it = items.get(pos);
            h.badge.setVisibility(it.video ? View.VISIBLE : View.GONE);
            if (it.video) h.badge.setText(Media.duration(it.duration));
            h.img.setImageDrawable(null);
            io.execute(() -> {
                Bitmap b = null;
                try {
                    b = getContentResolver().loadThumbnail(it.uri, new Size(320, 320), null);
                } catch (Throwable ignored) { }
                final Bitmap fb = b;
                ui.post(() -> { if (fb != null) h.img.setImageBitmap(fb); });
            });
            h.itemView.setOnClickListener(v -> open(it));
            h.itemView.setOnLongClickListener(v -> { actions(it); return true; });
        }

        @Override public int getItemCount() { return items.size(); }
    }

    private static class Holder extends RecyclerView.ViewHolder {
        ImageView img; TextView badge;
        Holder(View v) {
            super(v);
            img = v.findViewById(R.id.iThumb);
            badge = v.findViewById(R.id.iBadge);
        }
    }

    private void open(Item it) {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(it.uri, it.video ? "video/mp4" : "image/jpeg");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivity(i); }
        catch (Exception e) { toast("Ochadigan ilova yo'q"); }
    }

    private void actions(final Item it) {
        new AlertDialog.Builder(this)
                .setTitle(it.name)
                .setItems(new String[]{getString(R.string.share), getString(R.string.delete)},
                        (d, w) -> { if (w == 0) share(it); else delete(it); })
                .show();
    }

    private void share(Item it) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType(it.video ? "video/mp4" : "image/jpeg");
        i.putExtra(Intent.EXTRA_STREAM, it.uri);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(i, getString(R.string.share)));
    }

    private void delete(Item it) {
        try {
            int n = getContentResolver().delete(it.uri, null, null);
            if (n > 0) { toast("O'chirildi"); load(); }
            else toast("O'chirib bo'lmadi");
        } catch (SecurityException e) {
            toast("Tizim ruxsat so'rayapti — Galereya ilovasidan o'chiring");
        } catch (Exception e) {
            toast("Xato: " + e.getMessage());
        }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onDestroy() { io.shutdown(); super.onDestroy(); }
}
