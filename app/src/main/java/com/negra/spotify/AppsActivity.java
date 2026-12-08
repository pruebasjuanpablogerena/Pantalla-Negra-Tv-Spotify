package com.negra.spotify;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import java.util.*;

/** Pantalla para agregar o quitar las apps que activan la pantalla negra. */
public class AppsActivity extends Activity {
    private LinearLayout l;
    private Set<String> elegidas;
    private TextView titulo;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setPadding(0, dp(20), 0, dp(20));
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(0xFF0C0D14);
        sv.addView(l);
        setContentView(sv);
    }

    @Override protected void onResume() { super.onResume(); construir(); }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private TextView texto(String t, int tam, int color) {
        TextView x = new TextView(this);
        x.setText(t);
        x.setTextSize(tam);
        x.setTextColor(color);
        x.setGravity(Gravity.CENTER);
        x.setPadding(dp(20), 0, dp(20), dp(8));
        l.addView(x);
        return x;
    }

    private GradientDrawable fondo(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(14));
        return g;
    }

    private Button fila(String t, Drawable icono, boolean activa, Runnable r) {
        Button x = new Button(this);
        x.setText((activa ? "✔  " : "＋  ") + t);
        x.setAllCaps(false);
        x.setTextSize(16);
        x.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        x.setTextColor(activa ? 0xFFFFFFFF : 0xFFB6BAC8);
        x.setStateListAnimator(null);
        int normal = activa ? 0xFF24304A : 0xFF1B1D2A;
        x.setBackground(fondo(normal));
        x.setOnFocusChangeListener((v, foco) -> v.setBackground(fondo(foco ? 0xFF6D4AE8 : normal)));
        if (icono != null) {
            icono.setBounds(0, 0, dp(32), dp(32));
            x.setCompoundDrawables(icono, null, null, null);
            x.setCompoundDrawablePadding(dp(12));
        }
        x.setPadding(dp(16), 0, dp(16), 0);
        x.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(520), dp(54));
        lp.setMargins(0, dp(4), 0, dp(4));
        l.addView(x, lp);
        return x;
    }

    private static class Item {
        String paquete, nombre; Drawable icono; boolean conocida;
    }

    /** Apps instaladas con icono en el menú (TV o móvil). */
    private List<Item> instaladas() {
        PackageManager pm = getPackageManager();
        Map<String, Item> m = new LinkedHashMap<>();
        for (String cat : new String[] { Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER }) {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(cat);
            for (ResolveInfo r : pm.queryIntentActivities(i, 0)) {
                String p = r.activityInfo.packageName;
                if (p.equals(getPackageName()) || m.containsKey(p)) continue;
                Item it = new Item();
                it.paquete = p;
                it.nombre = String.valueOf(r.loadLabel(pm));
                it.icono = r.loadIcon(pm);
                it.conocida = Apps.nombreConocido(p) != null;
                m.put(p, it);
            }
        }
        List<Item> lista = new ArrayList<>(m.values());
        Collections.sort(lista, (a, c) -> {
            if (a.conocida != c.conocida) return a.conocida ? -1 : 1;
            return a.nombre.compareToIgnoreCase(c.nombre);
        });
        return lista;
    }

    private void alternar(String paquete) {
        // si el paquete está cubierto por una entrada más general (ej. com.spotify), se quita esa entrada
        Set<String> n = new TreeSet<>(elegidas);
        boolean quitado = false;
        for (String x : elegidas) {
            if (paquete.equals(x) || paquete.startsWith(x + ".")) { n.remove(x); quitado = true; }
        }
        if (!quitado) n.add(paquete);
        Apps.guardar(this, n);
        construir();
    }

    private void construir() {
        l.removeAllViews();
        elegidas = Apps.leer(this);
        texto("Apps con pantalla negra", 28, 0xFFFFFFFF);
        titulo = texto("Elige las apps que oscurecen la pantalla mientras suenan.\nPulsa una app para agregarla o quitarla.", 14, 0xFF9CA3AF);
        List<Item> lista = instaladas();

        Button volver = new Button(this);
        volver.setText("←  Listo, volver");
        volver.setAllCaps(false);
        volver.setTextSize(16);
        volver.setTextColor(0xFFFFFFFF);
        volver.setStateListAnimator(null);
        volver.setBackground(fondo(0xFF6D4AE8));
        volver.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(dp(520), dp(54));
        vp.setMargins(0, dp(4), 0, dp(10));
        l.addView(volver, vp);

        texto("ACTIVAS (" + elegidas.size() + ")", 13, 0xFFA78BFA);
        Set<String> mostradas = new HashSet<>();
        boolean hay = false;
        for (Item it : lista) {
            if (Apps.coincide(elegidas, it.paquete)) {
                hay = true;
                mostradas.add(it.paquete);
                fila(it.nombre, it.icono, true, () -> alternar(it.paquete));
            }
        }
        // entradas elegidas que no están instaladas (se pueden quitar igual)
        for (String x : elegidas) {
            boolean cubierta = false;
            for (String p : mostradas) if (p.equals(x) || p.startsWith(x + ".")) cubierta = true;
            if (!cubierta) {
                hay = true;
                String n = Apps.nombreConocido(x);
                fila((n != null ? n : x) + "  (no instalada)", null, true, () -> alternar(x));
            }
        }
        if (!hay) texto("Ninguna: la pantalla negra no se activará.", 14, 0xFF9CA3AF);

        texto("\nAPPS INSTALADAS EN TU TV", 13, 0xFFA78BFA);
        for (Item it : lista)
            if (!Apps.coincide(elegidas, it.paquete))
                fila(it.nombre, it.icono, false, () -> alternar(it.paquete));
    }
}
