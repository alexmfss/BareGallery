package me.baregallery;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.LruCache;
import android.util.Size;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    static final class Item {
        final Uri uri; final boolean video;
        Item(Uri u, boolean v) { uri = u; video = v; }
    }
    static final List<Item> items = new ArrayList<>();
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final LruCache<Uri, Bitmap> cache = new LruCache<Uri, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 8)) {
        @Override protected int sizeOf(Uri k, Bitmap b) { return b.getByteCount(); }
    };
    private GridView grid;
    private BaseAdapter adapter;
    private int cell;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cell = getResources().getDisplayMetrics().widthPixels / 3;
        grid = new GridView(this);
        grid.setNumColumns(3);
        grid.setVerticalSpacing(4);
        grid.setHorizontalSpacing(4);
        adapter = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int p) { return items.get(p); }
            public long getItemId(int p) { return p; }
            public View getView(int p, View old, ViewGroup parent) {
                FrameLayout f = (FrameLayout) old;
                if (f == null) {
                    f = new FrameLayout(MainActivity.this);
                    f.setLayoutParams(new AbsListView.LayoutParams(-1, cell));
                    ImageView img = new ImageView(MainActivity.this);
                    img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    f.addView(img, -1, -1);
                    TextView play = new TextView(MainActivity.this);
                    play.setText("▶");
                    play.setTextSize(24);
                    play.setTextColor(-1);
                    f.addView(play, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
                }
                thumb((ImageView) f.getChildAt(0), items.get(p).uri);
                f.getChildAt(1).setVisibility(items.get(p).video ? View.VISIBLE : View.GONE);
                return f;
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) ->
                startActivity(new Intent(this, ViewActivity.class).putExtra("pos", pos)));
        setContentView(grid);
        if (!allowed()) requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 1);
    }

    private void thumb(ImageView view, Uri uri) {
        view.setTag(uri);
        Bitmap hit = cache.get(uri);
        view.setImageBitmap(hit);
        if (hit != null) return;
        pool.execute(() -> {
            if (!uri.equals(view.getTag())) return; // scrolled away
            try {
                Bitmap bmp = getContentResolver().loadThumbnail(uri, new Size(cell, cell), null);
                cache.put(uri, bmp);
                view.post(() -> { if (uri.equals(view.getTag())) view.setImageBitmap(bmp); });
            } catch (Exception ignored) { }
        });
    }

    private boolean allowed() {
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) { load(); }
    @Override protected void onResume() { super.onResume(); load(); }

    private void load() {
        if (!allowed()) return;
        items.clear();
        try (Cursor c = getContentResolver().query(MediaStore.Files.getContentUri("external"),
                new String[]{"_id", "media_type"}, "media_type IN (1,3)", null, "date_added DESC")) {
            while (c != null && c.moveToNext()) {
                boolean video = c.getInt(1) == 3;
                Uri base = video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
                items.add(new Item(ContentUris.withAppendedId(base, c.getLong(0)), video));
            }
        }
        adapter.notifyDataSetChanged();
    }
}
