package com.negra.spotify;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;

public class MainActivity extends Activity {
    private SharedPreferences p;
    private Button on, tiempo;
    private TextView estado;
    private LinearLayout l;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = getSharedPreferences("cfg", 0);
        l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        estado = new TextView(this);
        estado.setGravity(Gravity.CENTER);
        l.addView(estado);
        on = boton("", () -> { p.edit().putBoolean("on", !p.getBoolean("on", true)).apply(); servicio(); });
        tiempo = boton("", () -> {
            int m = p.getInt("min", 5);
            p.edit().putInt("min", m == 1 ? 5 : m == 5 ? 10 : m == 10 ? 15 : 1).apply();
        });
        boton("1. Permitir acceso de uso", () -> abrir(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        boton("2. Permitir mostrar sobre otras apps", () -> abrir(new Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        boton("Poner pantalla negra ahora", () -> { if (Vigia.activo != null) Vigia.activo.probar(); });
        setContentView(l);
    }

    private Button boton(String texto, Runnable r) {
        Button x = new Button(this);
        x.setText(texto);
        x.setOnClickListener(v -> { r.run(); pintar(); });
        l.addView(x, new LinearLayout.LayoutParams(700, -2));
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

    @Override protected void onResume() { super.onResume(); servicio(); pintar(); }

    private void pintar() {
        AppOpsManager a = getSystemService(AppOpsManager.class);
        boolean uso = a.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
        estado.setText("Acceso de uso: " + (uso ? "SÍ" : "NO")
            + "   Mostrar encima: " + (Settings.canDrawOverlays(this) ? "SÍ" : "NO"));
        on.setText(p.getBoolean("on", true) ? "ACTIVADA (pulsa para desactivar)" : "DESACTIVADA (pulsa para activar)");
        tiempo.setText("Oscurecer a los " + p.getInt("min", 5) + " min");
    }
}
