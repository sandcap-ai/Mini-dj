package it.mond.daur.ziaoverlay;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Movie;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;
import java.io.File;

/**
 * Offline performance animator for the 16-frame Zia_movimenti_v3.gif.
 * The scenes are a demonstration, NOT an analysis of ChatGPT voice or activity.
 */
public class AvatarMotionView extends View {
    public static final int ASCOLTO = 0;
    public static final int PARLO = 1;
    public static final int SCRIVO = 2;
    public static final int AUTO = 3;
    private static final int FRAME_MS = 150;
    private static final int FRAME_COUNT = 16;
    private static final long TRANSITION_MS = 165;
    private static final int[] LISTEN_FRAMES = {0, 0, 1, 0, 2, 1, 0, 0, 3, 0, 1, 0};
    private static final int[] LISTEN_TIMES = {830, 560, 160, 920, 160, 220, 790, 600, 150, 860, 180, 680};
    private static final int[] TALK_FRAMES = {4, 5, 6, 5, 4, 7, 8, 9, 7, 5, 4, 11, 4, 6, 8, 10, 5, 4, 11, 4};
    private static final int[] TALK_TIMES = {250, 120, 160, 125, 260, 130, 145, 150, 115, 165, 370, 210, 240, 135, 175, 150, 155, 290, 195, 410};
    private static final int[] WRITE_FRAMES = {12, 13, 14, 13, 15, 14, 12, 13, 15, 12, 14, 13};
    private static final int[] WRITE_TIMES = {310, 180, 240, 230, 360, 260, 420, 190, 350, 260, 300, 420};
    private static final int[] AUTO_STATES = {ASCOLTO, PARLO, ASCOLTO, SCRIVO, PARLO, ASCOLTO, SCRIVO};
    private static final int[] AUTO_TIMES = {2700, 4350, 1150, 5100, 2550, 1550, 4800};
    private final Bitmap[] frames = new Bitmap[FRAME_COUNT];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private int mode = AUTO;
    private long modeSince = SystemClock.uptimeMillis();
    private int activeFrame = -1;
    private int formerFrame = -1;
    private long transitionSince;
    private final boolean loaded;

    public AvatarMotionView(Context context, File file) {
        super(context);
        Movie movie = Movie.decodeFile(file.getAbsolutePath());
        if (movie == null || movie.width() < 1 || movie.height() < 1) {
            loaded = false;
            return;
        }
        // Decode exactly once: seeking the GIF on each draw creates visible judder.
        for (int i = 0; i < FRAME_COUNT; i++) {
            Bitmap frame = Bitmap.createBitmap(movie.width(), movie.height(), Bitmap.Config.ARGB_8888);
            Canvas buffer = new Canvas(frame);
            int duration = movie.duration();
            int timestamp = i * FRAME_MS;
            if (duration > 0) timestamp = Math.min(timestamp, duration - 1);
            movie.setTime(timestamp);
            movie.draw(buffer, 0, 0);
            frames[i] = frame;
        }
        loaded = true;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public boolean isLoaded() { return loaded; }

    public void setMode(int next) {
        if (next < ASCOLTO || next > AUTO || next == mode) return;
        mode = next;
        modeSince = SystemClock.uptimeMillis();
        invalidate();
    }

    private static int timedFrame(long elapsed, int[] poses, int[] durations) {
        int sum = 0;
        for (int d : durations) sum += d;
        long cursor = elapsed % sum;
        for (int i = 0; i < durations.length; i++) {
            if (cursor < durations[i]) return poses[i];
            cursor -= durations[i];
        }
        return poses[poses.length - 1];
    }

    private int chooseFrame(long now) {
        long elapsed = Math.max(0, now - modeSince);
        int scene = mode;
        long localTime = elapsed;
        if (mode == AUTO) {
            int total = 0;
            for (int duration : AUTO_TIMES) total += duration;
            long cursor = elapsed % total;
            for (int i = 0; i < AUTO_TIMES.length; i++) {
                if (cursor < AUTO_TIMES[i]) {
                    scene = AUTO_STATES[i];
                    localTime = cursor;
                    break;
                }
                cursor -= AUTO_TIMES[i];
            }
        }
        if (scene == PARLO) return timedFrame(localTime, TALK_FRAMES, TALK_TIMES);
        if (scene == SCRIVO) return timedFrame(localTime, WRITE_FRAMES, WRITE_TIMES);
        return timedFrame(localTime, LISTEN_FRAMES, LISTEN_TIMES);
    }

    private void drawPose(Canvas canvas, int index, int alpha) {
        if (index < 0 || index >= FRAME_COUNT || frames[index] == null || alpha <= 0) return;
        Bitmap image = frames[index];
        float scale = Math.min((float) getWidth() / image.getWidth(), (float) getHeight() / image.getHeight());
        float x = (getWidth() - image.getWidth() * scale) / 2f;
        float y = (getHeight() - image.getHeight() * scale) / 2f;
        paint.setAlpha(alpha);
        canvas.drawBitmap(image, null,
            new android.graphics.RectF(x, y, x + image.getWidth() * scale, y + image.getHeight() * scale), paint);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(Color.BLACK);
        if (!loaded) return;
        long now = SystemClock.uptimeMillis();
        int requested = chooseFrame(now);
        if (activeFrame != requested) {
            formerFrame = activeFrame;
            activeFrame = requested;
            transitionSince = now;
        }
        long age = now - transitionSince;
        if (formerFrame >= 0 && age < TRANSITION_MS) {
            float fraction = Math.min(1f, (float) age / TRANSITION_MS);
            drawPose(canvas, formerFrame, Math.round(255f * (1f - fraction)));
            drawPose(canvas, activeFrame, Math.round(255f * fraction));
            postInvalidateDelayed(32);
        } else {
            formerFrame = -1;
            drawPose(canvas, activeFrame, 255);
            postInvalidateDelayed(70);
        }
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        for (int i = 0; i < frames.length; i++) {
            if (frames[i] != null && !frames[i].isRecycled()) frames[i].recycle();
            frames[i] = null;
        }
    }
}
