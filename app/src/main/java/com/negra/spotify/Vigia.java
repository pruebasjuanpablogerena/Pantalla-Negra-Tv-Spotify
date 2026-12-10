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
    private boolean conectada, cerrando;
    private NotificationManager nm;
    String error = "";
    boolean musicaOn;
    int eventos;
    long restante;
    private final android.content.BroadcastReceiver inicio = new android.content.BroadcastReceiver() {
        @Override public void onReceive(android.content.Context c, Intent i) {
            if (negra) { prueba = false; quitar(); }
        }
    };

    private final Runnable ciclo = new Runnable() {
        @Override public void run() {
            try { revisar(); } catch (Throwable t) { error = t.toString(); }
            h.postDelayed(this, 2000);
        }
    };

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        activo = this;
        nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("v", "Estado de Centro TV", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel("e", "Avisos de Centro TV", NotificationManager.IMPORTANCE_HIGH));
        startForeground(1, estado());
        revisado = System.currentTimeMillis() - 12 * 3600000L;
        h.post(ciclo);
        avisar("Centro TV activada");
        android.content.IntentFilter f = new android.content.IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(inicio, f, RECEIVER_EXPORTED);
        else registerReceiver(inicio, f);
    }

    @Override public void onDestroy() { cerrando = true; unregisterReceiver(inicio); h.removeCallbacks(ciclo); quitar(); activo = null; avisar("Centro TV desactivada"); }

    /** Última app abierta, sin contar inicio, protector ni esta app. */
    private void leerApp() {
        long ahora = System.currentTimeMillis();
        UsageEvents ev = getSystemService(UsageStatsManager.class).queryEvents(revisado, ahora);
        UsageEvents.Event e = new UsageEvents.Event();
        while (ev != null && ev.hasNextEvent()) {
            ev.getNextEvent(e);
            eventos++;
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
        musicaOn = musica;
        boolean spotify = elegida(ultima);
        boolean sonando = spotify && musica;
        // conectada: Spotify abierto, o sonando de fondo
        boolean ahora = elegida(delante) || sonando;
        if (ahora != conectada) {
            conectada = ahora;
            avisar(ahora ? "Centro TV conectada con " + nombre(ultima) : "Centro TV desconectada");
            actualizarEstado();
        }
        long espera = getSharedPreferences("cfg", 0).getInt("min", 5) * 60000L;
        restante = (sonando && vista != null && !negra)
            ? Math.max(0, (espera - (SystemClock.elapsedRealtime() - desde)) / 1000) : 0;
        if (sonando) {
            silencio = 0;
            if (vista == null) { desde = SystemClock.elapsedRealtime(); poner(false); }
            else if (!negra && SystemClock.elapsedRealtime() - desde >= espera) poner(true);
        } else if (!prueba && vista != null && ++silencio >= 4) quitar();
    }

    private PendingIntent abrirApp() {
        return PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    }

    /** Notificación fija del panel: lo que está activo en este momento. */
    private Notification estado() {
        String t = negra ? "Pantalla oscura mientras suena la música"
            : conectada ? "Conectada con " + nombre(ultima) : "Activa · esperando música";
        return new Notification.Builder(this, "v").setContentTitle("Centro TV activa").setContentText(t)
            .setSmallIcon(R.drawable.icono).setOngoing(true).setContentIntent(abrirApp()).build();
    }

    private void actualizarEstado() { if (!cerrando) nm.notify(1, estado()); }

    /** Aviso emergente + queda en el panel de notificaciones unos segundos. */
    /** Cartel arriba de la pantalla: no depende de las notificaciones del sistema. */
    private void banner(String texto) {
        if (!Settings.canDrawOverlays(this)) return;
        android.widget.TextView t = new android.widget.TextView(this);
        t.setText(texto);
        t.setTextSize(18);
        t.setTextColor(android.graphics.Color.WHITE);
        t.setBackgroundColor(0xE66D4AE8);
        t.setPadding(40, 20, 40, 20);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            android.graphics.PixelFormat.TRANSLUCENT);
        lp.gravity = android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL;
        lp.y = 40;
        WindowManager wm = getSystemService(WindowManager.class);
        wm.addView(t, lp);
        h.postDelayed(() -> { try { wm.removeView(t); } catch (RuntimeException e) { /* ya cerrado */ } }, 6000);
    }

    private void avisar(String texto) {
        banner(texto);
        if (!nm.areNotificationsEnabled()) { error = "Notificaciones bloqueadas: permítelas en la app"; return; }
        nm.notify(2, new Notification.Builder(this, "e").setContentTitle("Centro TV").setContentText(texto)
            .setSmallIcon(R.drawable.icono).setAutoCancel(true).setTimeoutAfter(15000)
            .setContentIntent(abrirApp()).build());
    }

    private boolean elegida(String p) {
        android.content.SharedPreferences c = getSharedPreferences("cfg", 0);
        if (!c.contains("apps")) return p.startsWith("com.spotify");
        return c.getStringSet("apps", java.util.Collections.<String>emptySet()).contains(p);
    }

    private String nombre(String p) {
        try {
            return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(p, 0)).toString();
        } catch (android.content.pm.PackageManager.NameNotFoundException e) { return p; }
    }

    void probarAviso() { avisar("Así se ven los avisos de Centro TV"); }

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
        actualizarEstado();
    }

    private void quitar() {
        if (vista != null) getSystemService(WindowManager.class).removeView(vista);
        vista = null;
        negra = false;
        actualizarEstado();
    }
}
