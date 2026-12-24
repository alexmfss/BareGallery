package me.baregallery;

import android.app.Activity;
import android.graphics.ImageDecoder;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

public class ViewActivity extends Activity {
    private int pos;
    private ImageView image;
    private VideoView video;
    private GestureDetector swipe;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        pos = b != null ? b.getInt("pos") : getIntent().getIntExtra("pos", 0);
        android.net.Uri uri = getIntent().getData();
        if (uri != null) {
            String type = getIntent().getType();
            if (type == null) type = getContentResolver().getType(uri);
            MainActivity.items.clear();
            MainActivity.items.add(new MainActivity.Item(uri, type != null && type.startsWith("video/")));
            pos = 0;
        }
        if (pos >= MainActivity.items.size()) { finish(); return; }
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        image = new ImageView(this);
        video = new VideoView(this);
        root.addView(image, -1, -1);
        root.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        MediaController controls = new MediaController(this);
        controls.setAnchorView(root);
        video.setMediaController(controls);
        video.setOnPreparedListener(m -> video.start());
        swipe = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent a, MotionEvent c, float vx, float vy) {
                if (Math.abs(vx) < Math.abs(vy)) return false;
                int next = pos + (vx < 0 ? 1 : -1);
                if (next >= 0 && next < MainActivity.items.size()) { pos = next; show(); }
                return true;
            }
        });
        setContentView(root);
        show();
    }

    private void show() {
        MainActivity.Item item = MainActivity.items.get(pos);
        video.stopPlayback();
        image.setImageDrawable(null);
        video.setVisibility(item.video ? View.VISIBLE : View.GONE);
        image.setVisibility(item.video ? View.GONE : View.VISIBLE);
        if (item.video) { video.setVideoURI(item.uri); return; }
        int at = pos;
        new Thread(() -> {
            try {
                Drawable d = ImageDecoder.decodeDrawable(
                        ImageDecoder.createSource(getContentResolver(), item.uri), (dec, info, src) -> {
                            int big = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                            dec.setTargetSampleSize(Math.max(1, big / 2048));
                        });
                runOnUiThread(() -> {
                    if (at != pos) return;
                    image.setImageDrawable(d);
                    if (d instanceof AnimatedImageDrawable) ((AnimatedImageDrawable) d).start();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Can’t open this file", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (swipe != null) swipe.onTouchEvent(e);
        return super.dispatchTouchEvent(e);
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("pos", pos); }
}
