package com.negra.spotify;

import android.app.*;
import android.app.usage.*;
import android.content.Intent;
import android.graphics.*;
import android.media.AudioManager;
import android.os.*;
import android.provider.Settings;
import android.view.*;

public class Vigia extends Service {
    static Vigia activo;
    private final Handler h = new Handler(Looper.getMainLooper());
    private View vista;
    private boolean negra, prueba, pulsada;
    private long desde, revisado;
    private int silencio;
    String ultima = "";
    private String delante = "", anterior = "";
    private boolean conectada;
    private final android.content.BroadcastReceiver inicio = new android.content.BroadcastReceiver() {
        @Override public void onReceive(android.content.Context c, Intent i) {
            if (negra) { prueba = false; quitar(); }
        }
    };

    private final Runnable ciclo = new Runnable() {
        @Override public void run() { revisar(); h.postDelayed(this, 2000); }
    };

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        activo = this;
        NotificationChannel c = new NotificationChannel("v", "Vigilancia", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(c);
        startForeground(1, new Notification.Builder(this, "v")
            .setContentTitle("Pantalla Negra activa").setSmallIcon(R.drawable.icono).build());
        revisado = System.currentTimeMillis() - 12 * 3600000L;
        h.post(ciclo);
        avisar("Pantalla Negra activada");
        android.content.IntentFilter f = new android.content.IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(inicio, f, RECEIVER_EXPORTED);
        else registerReceiver(inicio, f);
    }

    @Override public void onDestroy() { unregisterReceiver(inicio); h.removeCallbacks(ciclo); quitar(); activo = null; avisar("Pantalla Negra desactivada"); }

    /** Última app abierta, sin contar inicio, protector ni esta app. */
    private void leerApp() {
        long ahora = System.currentTimeMillis();
        UsageEvents ev = getSystemService(UsageStatsManager.class).queryEvents(revisado, ahora);
        UsageEvents.Event e = new UsageEvents.Event();
        while (ev != null && ev.hasNextEvent()) {
            ev.getNextEvent(e);
            String p = e.getPackageName();
            if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED)
            {
                if (!p.contains("systemui") && !p.contains("ambient") && !p.contains("backdrop")
                    && !p.contains("dreamx")) delante = p;
            }
            if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED && !p.equals(getPackageName())
                && !p.contains("launcher") && !p.contains("ambient") && !p.contains("backdrop")
                && !p.contains("dreamx") && !p.contains("systemui")) ultima = p;
        }
        revisado = ahora - 10000;
    }

    private void revisar() {
        leerApp();
        if (!delante.equals(anterior)) {
            String salio = anterior;
            anterior = delante;
            android.content.SharedPreferences c = getSharedPreferences("cfg", 0);
            if (c.getBoolean("auto", false)
                    && c.getStringSet("cerrar", java.util.Collections.<String>emptySet()).contains(salio))
                h.postDelayed(() -> {
                    if (!delante.equals(salio))
                        getSystemService(ActivityManager.class).killBackgroundProcesses(salio);
                }, 8000);
        }
        boolean musica = getSystemService(AudioManager.class).isMusicActive();
        boolean spotify = elegida(ultima);
        boolean sonando = spotify && musica;
        // conectada: Spotify abierto, o sonando de fondo
        boolean ahora = elegida(delante) || sonando;
        if (ahora != conectada) {
            conectada = ahora;
            avisar(ahora ? "Pantalla Negra conectada con " + nombre(ultima) : "Pantalla Negra desconectada");
        }
        long espera = getSharedPreferences("cfg", 0).getInt("min", 5) * 60000L;
        if (sonando) {
            silencio = 0;
            if (vista == null) { desde = SystemClock.elapsedRealtime(); poner(false); }
            else if (!negra && SystemClock.elapsedRealtime() - desde >= espera) poner(true);
        } else if (!prueba && vista != null && ++silencio >= 4) quitar();
    }

    private void avisar(String texto) {
        if (!Settings.canDrawOverlays(this)) return;
        android.widget.TextView t = new android.widget.TextView(this);
        t.setText(texto);
        t.setTextSize(18);
        t.setTextColor(Color.WHITE);
        t.setBackgroundColor(0xE6178A3E);
        t.setPadding(40, 20, 40, 20);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = 40;
        WindowManager wm = getSystemService(WindowManager.class);
        wm.addView(t, lp);
        h.postDelayed(() -> wm.removeView(t), 6000);
    }

    private boolean elegida(String p) {
        return getSharedPreferences("cfg", 0).getStringSet("apps",
            java.util.Collections.singleton("com.spotify.tv.android")).contains(p);
    }

    private String nombre(String p) {
        try {
            return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(p, 0)).toString();
        } catch (android.content.pm.PackageManager.NameNotFoundException e) { return p; }
    }

    void probarAviso() { avisar("Así se ven los avisos de Pantalla Negra"); }

    void probar() { prueba = true; poner(true); }

    /** oscura=false: punto invisible que frena el protector mientras cuenta. */
    private void poner(boolean oscura) {
        if (!Settings.canDrawOverlays(this)) return;
        WindowManager wm = getSystemService(WindowManager.class);
        int t = oscura ? -1 : 1;
        int f = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | (oscura
            ? WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            : WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(t, t,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, f, PixelFormat.TRANSLUCENT);
        boolean nueva = vista == null;
        if (nueva) {
            vista = new View(this) {
                @Override public boolean dispatchKeyEvent(KeyEvent e) {
                    int k = e.getKeyCode();
                    if (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN
                        || k == KeyEvent.KEYCODE_VOLUME_MUTE || KeyEvent.isMediaSessionKey(k))
                        return super.dispatchKeyEvent(e);
                    if (e.getAction() == KeyEvent.ACTION_DOWN) pulsada = true;
                    else if (pulsada) { prueba = false; quitar(); }
                    return true;
                }
            };
            vista.setFocusable(true);
        }
        negra = oscura;
        pulsada = false;
        vista.setBackgroundColor(oscura ? Color.BLACK : Color.TRANSPARENT);
        if (nueva) wm.addView(vista, lp); else wm.updateViewLayout(vista, lp);
        if (oscura) vista.requestFocus();
    }

    private void quitar() {
        if (vista != null) getSystemService(WindowManager.class).removeView(vista);
        vista = null;
        negra = false;
    }
}
