package com.negra.spotify;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;

public class MainActivity extends Activity {
    private SharedPreferences p;
    private Button on, tiempo, apps;
    private TextView estado;
    private LinearLayout l;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = getSharedPreferences("cfg", 0);
        l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(0, dp(20), 0, dp(20));
        texto("\u263E  Pantalla Negra", 30, 0xFFFFFFFF);
        texto("Tu música o radio sigue, la pantalla descansa", 14, 0xFF9CA3AF);
        estado = texto("", 14, 0xFFA78BFA);
        on = boton("", () -> { p.edit().putBoolean("on", !p.getBoolean("on", true)).apply(); servicio(); });
        tiempo = boton("", () -> {
            int m = p.getInt("min", 5);
            p.edit().putInt("min", m == 1 ? 5 : m == 5 ? 10 : m == 10 ? 15 : 1).apply();
        });
        apps = boton("", () -> startActivity(new Intent(this, AppsActivity.class)));
        boton("1. Permitir acceso de uso", () -> abrir(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        boton("2. Permitir mostrar sobre otras apps", () -> abrir(new Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        boton("Poner pantalla negra ahora", () -> { if (Vigia.activo != null) Vigia.activo.probar(); });
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(0xFF0C0D14);
        sv.addView(l);
        setContentView(sv);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private TextView texto(String t, int tam, int color) {
        TextView x = new TextView(this);
        x.setText(t);
        x.setTextSize(tam);
        x.setTextColor(color);
        x.setGravity(Gravity.CENTER);
        x.setPadding(0, 0, 0, dp(8));
        l.addView(x);
        return x;
    }

    private GradientDrawable fondo(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(14));
        return g;
    }

    private Button boton(String t, Runnable r) {
        Button x = new Button(this);
        x.setText(t);
        x.setAllCaps(false);
        x.setTextSize(16);
        x.setTextColor(0xFFFFFFFF);
        x.setStateListAnimator(null);
        x.setBackground(fondo(0xFF1B1D2A));
        x.setOnFocusChangeListener((v, foco) -> v.setBackground(fondo(foco ? 0xFF6D4AE8 : 0xFF1B1D2A)));
        x.setOnClickListener(v -> { r.run(); pintar(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(420), dp(50));
        lp.setMargins(0, dp(5), 0, dp(5));
        l.addView(x, lp);
        return x;
    }

    private void abrir(Intent i) {
        try { startActivity(i); }
        catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Tu TV no muestra este ajuste", Toast.LENGTH_LONG).show();
        }
    }

    private void servicio() {
        Intent i = new Intent(this, Vigia.class);
        if (p.getBoolean("on", true)) startForegroundService(i); else stopService(i);
    }

    @Override protected void onResume() { super.onResume(); servicio(); pintar(); l.postDelayed(this::pintar, 2500); }

    private void pintar() {
        AppOpsManager a = getSystemService(AppOpsManager.class);
        boolean uso = a.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
        estado.setText("Acceso de uso: " + (uso ? "SÍ" : "NO")
            + "   Mostrar encima: " + (Settings.canDrawOverlays(this) ? "SÍ" : "NO")
            + "\nÚltima app detectada: " + (Vigia.activo == null || Vigia.activo.ultima.isEmpty()
                ? "ninguna" : Vigia.activo.ultima));
        on.setText(p.getBoolean("on", true) ? "ACTIVADA (pulsa para desactivar)" : "DESACTIVADA (pulsa para activar)");
        java.util.Set<String> el = Apps.leer(this);
        apps.setText("Elegir apps (" + el.size() + ")  \u2192  agregar o quitar");
        tiempo.setText("Oscurecer a los " + p.getInt("min", 5) + " min");
    }
}
