package com.negra.spotify;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {
    private SharedPreferences p;
    private TextView pie;
    private Button on, tiempo, apps, cerrar, auto, uso, encima, acceso, avisos;
    // Android 14 o superior ya no deja cerrar otras apps
    private final boolean puedeCerrar = Build.VERSION.SDK_INT < 34;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = getSharedPreferences("cfg", 0);
        LinearLayout raiz = columna();
        raiz.setGravity(Gravity.CENTER_HORIZONTAL);
        raiz.setPadding(dp(24), dp(20), dp(24), dp(20));
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.icono);
        raiz.addView(logo, new LinearLayout.LayoutParams(dp(56), dp(56)));
        texto(raiz, "Centro TV", 28, 0xFFFFFFFF);
        texto(raiz, "Pantalla  ·  Aplicaciones  ·  Ajustes", 13, 0xFFA5B4FC);
        LinearLayout fila = new LinearLayout(this);
        raiz.addView(fila);

        LinearLayout a = tarjeta(fila, "\u263E  Pantalla");
        on = boton(a, () -> { p.edit().putBoolean("on", !p.getBoolean("on", true)).apply(); servicio(); });
        apps = boton(a, () -> elegir("apps", "¿Con qué apps se oscurece?"));
        tiempo = boton(a, () -> {
            int m = p.getInt("min", 5);
            p.edit().putInt("min", m == 1 ? 5 : m == 5 ? 10 : m == 10 ? 15 : 1).apply();
        });
        boton(a, () -> { if (Vigia.activo != null) Vigia.activo.probar(); }).setText("Oscurecer ahora");

        LinearLayout c = tarjeta(fila, "\u2715  Aplicaciones");
        cerrar = boton(c, () -> elegir("cerrar", "¿Qué apps quieres cerrar?"));
        auto = boton(c, () -> {
            if (puedeCerrar) p.edit().putBoolean("auto", !p.getBoolean("auto", false)).apply();
        });
        Button ahora = boton(c, () -> {
            ActivityManager am = getSystemService(ActivityManager.class);
            for (String x : lista("cerrar")) am.killBackgroundProcesses(x);
            aviso("Se pidió cerrar los procesos en segundo plano");
        });
        ahora.setText(puedeCerrar ? "Cerrar en segundo plano ahora" : "No disponible en tu Android");
        boton(c, this::forzar).setText("Forzar detención (manual)");

        LinearLayout d = tarjeta(fila, "\u2699  Ajustes");
        boton(d, this::fuentes).setText("Apps desconocidas");
        boton(d, this::reiniciar).setText("\u21BB Ir a Reiniciar");
        acceso = boton(d, () -> abrir(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        uso = boton(d, () -> abrir(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        encima = boton(d, () -> abrir(new Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        avisos = boton(d, this::notificaciones);
        pie = texto(raiz, "", 12, 0xFF9CA3AF);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[] {0xFF1E1642, 0xFF080A12}));
        sv.addView(raiz);
        setContentView(sv);
        on.requestFocus();
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    @Override public void onRequestPermissionsResult(int c, String[] p2, int[] r) { pintar(); }

    /** Probar notificación; si están bloqueadas, abre el ajuste para permitirlas. */
    private void notificaciones() {
        if (getSystemService(NotificationManager.class).areNotificationsEnabled()) {
            if (Vigia.activo != null) Vigia.activo.probarAviso(); else aviso("Activa primero la pantalla");
            return;
        }
        try {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        } catch (ActivityNotFoundException e) {
            abrir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        }
    }

    /** Atajo: abre Ajustes y el servicio de accesibilidad te deja en la opción Reiniciar, sin pulsarla. */
    private void reiniciar() {
        if (Reinicio.activo == null) {
            dialogo("Falta un permiso para el atajo")
                .setMessage("Android no permite abrir la pantalla Reiniciar directamente. Activa \"Centro TV (reinicio)\" "
                    + "en Accesibilidad y la app te llevará sola hasta la opción Reiniciar.")
                .setPositiveButton("Activar", (d, w) -> abrir(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .setNegativeButton("Ir a Ajustes", (d, w) -> {
                    aviso("Busca Sistema > Acerca de > Reiniciar");
                    abrir(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS));
                }).show();
            return;
        }
        Reinicio.activo.empezar();
        abrir(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS));
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private LinearLayout columna() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout tarjeta(LinearLayout fila, String titulo) {
        LinearLayout l = columna();
        l.setBackground(fondo(0xFF14151F));
        l.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(284), -1);
        lp.setMargins(dp(6), dp(4), dp(6), dp(8));
        fila.addView(l, lp);
        texto(l, titulo, 18, 0xFFA78BFA);
        return l;
    }

    private TextView texto(LinearLayout l, String t, int tam, int color) {
        TextView x = new TextView(this);
        x.setText(t);
        x.setTextSize(tam);
        x.setTextColor(color);
        x.setGravity(Gravity.CENTER);
        x.setPadding(0, 0, 0, dp(6));
        l.addView(x, new LinearLayout.LayoutParams(-1, -2));
        return x;
    }

    private GradientDrawable fondo(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(12));
        return g;
    }

    private Button boton(LinearLayout l, Runnable r) {
        Button x = new Button(this);
        x.setAllCaps(false);
        x.setTextColor(0xFFFFFFFF);
        x.setTextSize(13);
        x.setStateListAnimator(null);
        x.setBackground(fondo(0xFF222436));
        x.setOnFocusChangeListener((v, f) -> {
            v.setBackground(fondo(f ? 0xFF6D4AE8 : 0xFF222436));
            v.animate().scaleX(f ? 1.05f : 1f).scaleY(f ? 1.05f : 1f).setDuration(120);
        });
        x.setOnClickListener(v -> { r.run(); pintar(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
        lp.setMargins(0, dp(3), 0, dp(3));
        l.addView(x, lp);
        return x;
    }

    private Set<String> lista(String clave) {
        return new HashSet<>(p.getStringSet(clave, clave.equals("apps")
            ? Collections.singleton("com.spotify.tv.android") : Collections.<String>emptySet()));
    }

    private Map<String, String> instaladas() {
        PackageManager pm = getPackageManager();
        Map<String, String> m = new HashMap<>();
        for (String cat : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER})
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
                String pkg = r.activityInfo.packageName;
                if (!pkg.equals(getPackageName())) m.put(pkg, r.loadLabel(pm).toString());
            }
        return m;
    }

    private AlertDialog.Builder dialogo(String titulo) {
        return new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert).setTitle(titulo);
    }

    private void elegir(String clave, String titulo) {
        Map<String, String> m = instaladas();
        List<String> ids = new ArrayList<>(m.keySet());
        ids.sort((x, y) -> m.get(x).compareToIgnoreCase(m.get(y)));
        Set<String> sel = lista(clave);
        CharSequence[] nombres = new CharSequence[ids.size()];
        boolean[] marcadas = new boolean[ids.size()];
        for (int i = 0; i < ids.size(); i++) {
            nombres[i] = m.get(ids.get(i));
            marcadas[i] = sel.contains(ids.get(i));
        }
        dialogo(titulo)
            .setMultiChoiceItems(nombres, marcadas, (d, i, si) -> {
                if (si) sel.add(ids.get(i)); else sel.remove(ids.get(i));
            })
            .setPositiveButton("Guardar", (d, w) -> { p.edit().putStringSet(clave, sel).apply(); pintar(); })
            .setNegativeButton("Cancelar", null).show();
    }

    /** Abre la ficha del sistema, donde está el botón "Forzar detención". */
    private void forzar() {
        Map<String, String> m = instaladas();
        List<String> ids = new ArrayList<>(lista("cerrar"));
        ids.retainAll(m.keySet());
        if (ids.isEmpty()) { aviso("Primero elige las apps a cerrar"); return; }
        CharSequence[] nombres = new CharSequence[ids.size()];
        for (int i = 0; i < ids.size(); i++) nombres[i] = m.get(ids.get(i));
        dialogo("Elige y pulsa \"Forzar detención\"").setItems(nombres, (d, i) -> abrir(new Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ids.get(i))))).show();
    }

    private void aviso(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    /** Abre la lista del sistema de permisos para instalar apps; si no existe, Seguridad. */
    private void fuentes() {
        for (String ruta : new String[] {Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Settings.ACTION_SECURITY_SETTINGS, Settings.ACTION_SETTINGS}) {
            try {
                startActivity(new Intent(ruta));
                return;
            } catch (ActivityNotFoundException | SecurityException e) { /* probar la siguiente */ }
        }
        aviso("Tu TV no permite abrir este ajuste");
    }

    private void abrir(Intent i) {
        try { startActivity(i); }
        catch (ActivityNotFoundException e) { aviso("Tu TV no muestra este ajuste"); }
    }

    private void servicio() {
        Intent i = new Intent(this, Vigia.class);
try {
            if (p.getBoolean("on", true)) startForegroundService(i); else stopService(i);
        } catch (RuntimeException e) { aviso("No pudo iniciar: " + e); }
    }

    @Override protected void onResume() {
        super.onResume();
        servicio();
        pintar();
        pie.postDelayed(this::pintar, 2500);
    }

    private void pintar() {
        boolean u = getSystemService(AppOpsManager.class).unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
        uso.setText(u ? "\u2713 Acceso de uso" : "\u26A0 Permitir acceso de uso");
        acceso.setText(Reinicio.activo != null ? "\u2713 Atajo de reinicio" : "\u26A0 Activar atajo de reinicio");
        avisos.setText(getSystemService(NotificationManager.class).areNotificationsEnabled()
            ? "\u2713 Notificaciones (probar)" : "\u26A0 Permitir notificaciones");
        encima.setText(Settings.canDrawOverlays(this) ? "\u2713 Mostrar encima" : "\u26A0 Permitir mostrar encima");
        boolean activa = p.getBoolean("on", true);
        on.setText(activa ? "\u25CF Activada" : "\u25CB Desactivada");
        apps.setText("Apps elegidas: " + lista("apps").size());
        tiempo.setText("Oscurecer a los " + p.getInt("min", 5) + " min");
        cerrar.setText("Apps a cerrar: " + lista("cerrar").size());
        auto.setText(!puedeCerrar ? "Automático: no disponible"
            : "Automático al salir: " + (p.getBoolean("auto", false) ? "SÍ" : "NO"));
Vigia v = Vigia.activo;
        pie.setText(v == null ? "Servicio: DETENIDO" : "Servicio: activo   Música: " + (v.musicaOn ? "sí" : "no")
            + "   Eventos leídos: " + v.eventos
            + "\nÚltima app: " + (v.ultima.isEmpty() ? "ninguna" : v.ultima)
            + (v.restante > 0 ? "\nSe oscurece en " + v.restante + " s" : "")
            + (v.error.isEmpty() ? "" : "\nError: " + v.error));
    }
}
