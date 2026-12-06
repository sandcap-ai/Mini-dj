package it.mond.daur.ziaoverlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Movie;
import android.os.SystemClock;
import android.view.View;
import java.io.File;

/**
 * Animates the 16-frame, 150-ms storyboard of Zia_movimenti_v3.gif.
 * States reflect the user's manual choice or a DEMONSTRATION cycle; no access
 * to ChatGPT audio, microphone or activity status is implied.
 */
public class AvatarMotionView extends View {
    public static final int ASCOLTO = 0;
    public static final int PARLO = 1;
    public static final int SCRIVO = 2;
    public static final int AUTO = 3;
    private static final int FRAME_MS = 150;
    private final Movie movie;
    private int mode = AUTO;
    private long modeSince = SystemClock.uptimeMillis();
    private static final int[] LISTEN_SEQUENCE = {0,0,1,1,2,2,3,1};
    private static final int[] TALK_SEQUENCE = {4,5,4,6,7,8,9,11,10,8,5,4,11,11};
    private static final int[] TALK_DURATIONS = {155,135,115,180,140,150,135,120,190,155,125,115,280,190};
    private static final int[] WRITE_SEQUENCE = {12,13,14,13,14,15,14,13,12,15};

    public AvatarMotionView(Context context, File file) {
        super(context);
        movie = Movie.decodeFile(file.getAbsolutePath());
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }
    public boolean isLoaded() { return movie != null && movie.width() > 0 && movie.height() > 0; }
    public void setMode(int next) {
        if (next != ASCOLTO && next != PARLO && next != SCRIVO && next != AUTO) return;
        mode = next;
        modeSince = SystemClock.uptimeMillis();
        invalidate();
    }
    private static int frameByIntervals(long elapsedMs, int[] sequence, int[] durations) {
        long full = 0;
        for (int duration : durations) full += duration;
        if (full == 0) return sequence[0];
        long pos = elapsedMs % full;
        for (int i = 0; i < durations.length; i++) {
            if (pos < durations[i]) return sequence[i];
            pos -= durations[i];
        }
        return sequence[sequence.length - 1];
    }
    private int chooseFrame(long now) {
        long elapsed = Math.max(0L, now - modeSince);
        int state = mode;
        long stageElapsed = elapsed;
        if (mode == AUTO) {
            long phase = elapsed % 14400L;
            // The auto mode is an acting loop, not real speech detection.
            if (phase < 3000) { state = ASCOLTO; stageElapsed = phase; }
            else if (phase < 7400) { state = PARLO; stageElapsed = phase - 3000; }
            else if (phase < 12400) { state = SCRIVO; stageElapsed = phase - 7400; }
            else { state = ASCOLTO; stageElapsed = phase - 12400; }
        }
        if (state == PARLO) return frameByIntervals(stageElapsed, TALK_SEQUENCE, TALK_DURATIONS);
        if (state == SCRIVO) return WRITE_SEQUENCE[(int)((stageElapsed / 265) % WRITE_SEQUENCE.length)];
        return LISTEN_SEQUENCE[(int)((stageElapsed / 470) % LISTEN_SEQUENCE.length)];
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(Color.BLACK);
        if (!isLoaded()) return;
        int frame = chooseFrame(SystemClock.uptimeMillis());
        int duration = movie.duration();
        int milliseconds = frame * FRAME_MS;
        if (duration > 0) milliseconds = Math.min(milliseconds, duration - 1);
        movie.setTime(milliseconds);
        float scale = Math.min((float)getWidth() / movie.width(), (float)getHeight() / movie.height());
        float left = (getWidth() - movie.width() * scale) / 2f;
        float top = (getHeight() - movie.height() * scale) / 2f;
        int save = canvas.save();
        canvas.translate(left, top);
        canvas.scale(scale, scale);
        movie.draw(canvas, 0, 0);
        canvas.restoreToCount(save);
        postInvalidateDelayed(75);
    }
}
