package it.mond.daur.ziaoverlay;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.graphics.Color;
import android.graphics.Movie;
import android.view.*;
import android.widget.*;
import java.io.*;

public class MainActivity extends Activity {
    private static final int PICK_IMAGE = 23;
    private TextView status;
    private int dp(int value) { return (int)(value * getResources().getDisplayMetrics().density); }
    private TextView label(LinearLayout parent, String message, float size) {
        TextView view = new TextView(this);
        view.setText(message); view.setTextSize(size); view.setTextColor(Color.WHITE);
        view.setPadding(0, dp(10), 0, dp(14));
        parent.addView(view);
        return view;
    }
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setPadding(dp(22), dp(26), dp(22), dp(24));
        screen.setBackgroundColor(Color.rgb(18,21,26));
        label(screen, "LA ZIA • FINESTRELLA", 23);
        label(screen, "Voce simulata e gesti naturali in una finestra sopra Mini DJ.", 15);
        status = label(screen, "", 13);
        Button pick = new Button(this);
        pick.setText("Scegli il volto animato (GIF v3)");
        pick.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, PICK_IMAGE);
        });
        screen.addView(pick);
        Button open = new Button(this);
        open.setText("Apri la finestrella");
        open.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            } else {
                Intent show = new Intent(this, OverlayService.class);
                show.setAction(OverlayService.SHOW);
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(show); else startService(show);
            }
        });
        screen.addView(open);
        Button close = new Button(this);
        close.setText("Chiudi la finestrella");
        close.setOnClickListener(v -> {
            Intent stop = new Intent(this, OverlayService.class); stop.setAction(OverlayService.STOP); startService(stop);
        });
        screen.addView(close);
        label(screen, "Auto alterna ascolto, parlato e scrittura in modo dimostrativo. Puoi scegliere manualmente lo stato nella finestrella. Non rileva la voce di ChatGPT né il mio lavoro reale.", 13);
        setContentView(screen);
    }
    @Override public void onResume() {
        super.onResume();
        if (status != null) {
            boolean hasGif = new File(getFilesDir(), "avatar.gif").exists();
            boolean v3 = getSharedPreferences("avatar", MODE_PRIVATE).getBoolean("storyboard_v3", false);
            status.setText((Settings.canDrawOverlays(this) ? "Permesso finestra: concesso." : "Permesso finestra: da concedere.") +
                (hasGif ? (v3 ? " Volto v3 importato: modalità disponibili." : " GIF precedente importata: usa la v3 per i nuovi movimenti.") : " Scegli prima la GIF del volto."));
        }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK_IMAGE || result != RESULT_OK || data == null || data.getData() == null) return;
        File gif = new File(getFilesDir(), "avatar.gif");
        try (InputStream source = getContentResolver().openInputStream(data.getData());
             OutputStream target = new FileOutputStream(gif)) {
            if (source == null) throw new IOException("File non accessibile");
            byte[] buffer = new byte[8192]; int n;
            while ((n = source.read(buffer)) > 0) target.write(buffer, 0, n);
        } catch (Exception ex) {
            status.setText("Impossibile importare l'immagine: " + ex.getMessage()); return;
        }
        try {
            Movie test = Movie.decodeFile(gif.getAbsolutePath());
            boolean v3 = test != null && test.width() == 311 && test.height() == 307 &&
                Math.abs(test.duration() - 2400) < 80;
            getSharedPreferences("avatar", MODE_PRIVATE).edit().putBoolean("storyboard_v3", v3).apply();
            status.setText(v3
                ? "GIF v3 caricata: Auto, Ascolta, Parla e Scrive. Apri la finestrella."
                : "GIF caricata. Per i movimenti separati, scegli Zia_movimenti_v3.gif.");
        } catch (Exception ex) { status.setText("GIF importata, ma formato non riconosciuto."); }
        Intent stop = new Intent(this, OverlayService.class);
        stop.setAction(OverlayService.STOP);
        startService(stop);
    }
}
