package it.mond.daur.ziaoverlay;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.File;

public class OverlayService extends Service {
    static final String SHOW = "it.mond.daur.ziaoverlay.SHOW";
    static final String STOP = "it.mond.daur.ziaoverlay.STOP";
    private WindowManager wm;
    private View panel;
    private AnimatedImageDrawable animation;
    private int dp(int n) { return (int)(getResources().getDisplayMetrics().density * n); }
    @Override public android.os.IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int flags, int startId) {
        if (i != null && STOP.equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY; }
        NotificationManager nm = (NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("zia_visible", "Finestrella della zia", NotificationManager.IMPORTANCE_LOW));
        Intent stop = new Intent(this, OverlayService.class); stop.setAction(STOP);
        PendingIntent cancel = PendingIntent.getService(this, 0, stop, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification note = new Notification.Builder(this, "zia_visible")
            .setContentTitle("La zia è sullo schermo")
            .setContentText("Trascina la barra per spostarla")
            .setSmallIcon(android.R.drawable.ic_menu_view).setOngoing(true)
            .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Chiudi", cancel).build())
            .build();
        startForeground(42, note);
        if (panel == null) showPanel();
        return START_STICKY;
    }
    private void showPanel() {
        final int width=dp(220), height=dp(222);
        wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(Color.rgb(19,22,26)); bg.setCornerRadius(dp(12)); bg.setStroke(dp(1),Color.rgb(123,135,150));
        root.setBackground(bg); root.setElevation(dp(12)); root.setClipToOutline(true);
        LinearLayout bar=new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL); bar.setBackgroundColor(Color.rgb(39,43,51));
        TextView drag=new TextView(this); drag.setText("  ⋮⋮  ZIA · ANTEPRIMA"); drag.setTextColor(Color.WHITE);
        drag.setTextSize(11); drag.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(drag,new LinearLayout.LayoutParams(0,dp(36),1));
        TextView close=new TextView(this); close.setText("×");close.setTextColor(Color.WHITE);
        close.setTextSize(24);close.setGravity(Gravity.CENTER);close.setContentDescription("Chiudi la finestrella");
        close.setOnClickListener(v->stopSelf());
        bar.addView(close,new LinearLayout.LayoutParams(dp(44),dp(36)));
        root.addView(bar,new LinearLayout.LayoutParams(-1,dp(36)));
        FrameLayout content=new FrameLayout(this);
        content.setBackgroundColor(Color.BLACK);
        File gif=new File(getFilesDir(),"avatar.gif");
        if(gif.exists()) {
            try {
                ImageDecoder.Source src=ImageDecoder.createSource(gif);
                android.graphics.drawable.Drawable image=ImageDecoder.decodeDrawable(src);
                ImageView photo=new ImageView(this);
                photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
                photo.setImageDrawable(image);
                content.addView(photo,new FrameLayout.LayoutParams(-1,-1));
                if(image instanceof AnimatedImageDrawable) {
                    animation=(AnimatedImageDrawable)image; animation.setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);animation.start();
                }
            } catch (Exception e) { addPlaceholder(content); }
        } else addPlaceholder(content);
        root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
            width,height,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.TOP|Gravity.START;lp.x=dp(14);lp.y=dp(105);
        drag.setOnTouchListener(new View.OnTouchListener() {
            float originX,originY;int initialX,initialY;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN) {
                    originX=e.getRawX();originY=e.getRawY(); initialX=lp.x;initialY=lp.y;return true;
                }
                if(e.getActionMasked()==MotionEvent.ACTION_MOVE) {
                    lp.x=Math.max(0,Math.min(getResources().getDisplayMetrics().widthPixels-width,initialX+(int)(e.getRawX()-originX)));
                    lp.y=Math.max(0,Math.min(getResources().getDisplayMetrics().heightPixels-height,initialY+(int)(e.getRawY()-originY)));
                    if(panel!=null) wm.updateViewLayout(panel,lp);
                    return true;
                }
                return e.getActionMasked()==MotionEvent.ACTION_UP;
            }
        });
        try { wm.addView(root,lp);panel=root; } catch(Exception e) {stopSelf();}
    }
    private void addPlaceholder(FrameLayout parent){
        TextView placeholder = new TextView(this);
        placeholder.setText("ZIA\n\nScegli la GIF\ndall'app");placeholder.setTextColor(Color.WHITE);placeholder.setTextSize(16);
        placeholder.setGravity(Gravity.CENTER);
        parent.addView(placeholder,new FrameLayout.LayoutParams(-1,-1));
    }
    @Override public void onDestroy() {
        if(animation!=null){animation.stop();animation=null;}
        if(panel!=null&&wm!=null){try{wm.removeView(panel);}catch(Exception ignored){}}
        panel=null;super.onDestroy();
    }
}
