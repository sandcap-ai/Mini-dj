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
    private AvatarMotionView motion;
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
        File gif = new File(getFilesDir(), "avatar.gif");
        boolean storyboard = gif.exists() &&
            getSharedPreferences("avatar", MODE_PRIVATE).getBoolean("storyboard_v3", false);
        final int width = dp(220), height = dp(storyboard ? 299 : 258);
        wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(Color.rgb(19,22,26)); bg.setCornerRadius(dp(12)); bg.setStroke(dp(1),Color.rgb(123,135,150));
        root.setBackground(bg); root.setElevation(dp(12)); root.setClipToOutline(true);
        LinearLayout bar=new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL); bar.setBackgroundColor(Color.rgb(39,43,51));
        TextView drag=new TextView(this);
        drag.setText(storyboard ? "  ⋮⋮  ZIA · MOVIMENTI" : "  ⋮⋮  ZIA · ANTEPRIMA");
        drag.setTextColor(Color.WHITE); drag.setTextSize(11); drag.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(drag,new LinearLayout.LayoutParams(0,dp(36),1));
        TextView close=new TextView(this); close.setText("×");close.setTextColor(Color.WHITE);
        close.setTextSize(24);close.setGravity(Gravity.CENTER);close.setContentDescription("Chiudi la finestrella");
        close.setOnClickListener(v->stopSelf());
        bar.addView(close,new LinearLayout.LayoutParams(dp(44),dp(36)));
        root.addView(bar,new LinearLayout.LayoutParams(-1,dp(36)));
        FrameLayout content=new FrameLayout(this);
        content.setBackgroundColor(Color.BLACK);
        if(gif.exists()) {
            try {
                if (storyboard) {
                    AvatarMotionView animated = new AvatarMotionView(this, gif);
                    if (!animated.isLoaded()) throw new IllegalStateException("GIF non compatibile");
                    motion = animated;
                    content.addView(animated, new FrameLayout.LayoutParams(-1,-1));
                } else {
                    ImageDecoder.Source src=ImageDecoder.createSource(gif);
                    Drawable image=ImageDecoder.decodeDrawable(src);
                    ImageView photo=new ImageView(this);
                    photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    photo.setImageDrawable(image);
                    content.addView(photo,new FrameLayout.LayoutParams(-1,-1));
                    if(image instanceof AnimatedImageDrawable) {
                        animation=(AnimatedImageDrawable)image;
                        animation.setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);
                        animation.start();
                    }
                }
            } catch (Exception e) { addPlaceholder(content); storyboard = false; motion = null; }
        } else addPlaceholder(content);
        root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        if (motion != null) {
            final String[] labels = {"Auto", "Ascolta", "Parla", "Scrive"};
            final int[] states = {AvatarMotionView.AUTO, AvatarMotionView.ASCOLTO,
                AvatarMotionView.PARLO, AvatarMotionView.SCRIVO};
            final TextView[] buttons = new TextView[labels.length];
            LinearLayout modes = new LinearLayout(this);
            modes.setPadding(dp(4), dp(3), dp(4), dp(3));
            modes.setBackgroundColor(Color.rgb(28,32,38));
            for (int i=0; i<labels.length; i++) {
                final int index=i;
                TextView choice = new TextView(this);
                choice.setText(labels[i]); choice.setTextColor(Color.WHITE);
                choice.setTextSize(11);choice.setGravity(Gravity.CENTER);
                choice.setContentDescription("Animazione: "+labels[i]);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,dp(36),1f);
                p.setMargins(dp(1),0,dp(1),0);
                modes.addView(choice,p);
                buttons[i]=choice;
                choice.setOnClickListener(v -> {
                    if (motion != null) motion.setMode(states[index]);
                    for (int k=0; k<buttons.length; k++)
                        if (buttons[k] != null) buttons[k].setBackgroundColor(
                            k==index ? Color.rgb(48,105,88) : Color.rgb(53,58,67));
                });
            }
            for (int k=0; k<buttons.length; k++)
                buttons[k].setBackgroundColor(k==0?Color.rgb(48,105,88):Color.rgb(53,58,67));
            root.addView(modes,new LinearLayout.LayoutParams(-1,dp(42)));
        }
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
        motion=null;
        if(panel!=null&&wm!=null){try{wm.removeView(panel);}catch(Exception ignored){}}
        panel=null;super.onDestroy();
    }
}
