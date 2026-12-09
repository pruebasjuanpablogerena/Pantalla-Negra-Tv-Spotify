package com.negra.spotify;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Acceso directo a la pantalla de "Reiniciar". Ajustes no tiene una pantalla
 * pública a la que apuntar, así que este servicio de accesibilidad abre Ajustes,
 * recorre los menús (Sistema > Acerca de) hasta ver "Reiniciar" y lo deja
 * resaltado. NO lo pulsa: eso lo hace la persona.
 * Solo trabaja unos segundos después de que se pulsa el botón de la app.
 */
public class Reinicio extends AccessibilityService {
    static Reinicio activo;

    private static final Pattern REINICIAR = Pattern.compile("(?i)^\\s*(reiniciar|restart|reboot)\\b.*");
    private static final Pattern ACERCA = Pattern.compile("(?i)^\\s*(acerca de|about)\\b.*");
    private static final Pattern SISTEMA = Pattern.compile("(?i)^\\s*(sistema|system)\\s*$");
    private static final Pattern PREFERENCIAS = Pattern.compile(
        "(?i)^\\s*(preferencias del dispositivo|device preferences|ajustes del dispositivo)\\s*$");
    private static final long DURACION = 45000;

    private final Handler h = new Handler(Looper.getMainLooper());
    private long limite;
    private boolean trabajando;
    private int desplazamientos;
    private long ultimaPulsacion;
    private final Set<String> pulsados = new HashSet<>();

    private final Runnable ciclo = new Runnable() {
        @Override public void run() {
            if (!trabajando) return;
            if (SystemClock.elapsedRealtime() > limite) {
                trabajando = false;
                aviso("No llegué a Reiniciar. Búscalo en Ajustes > Sistema");
                return;
            }
            try { paso(); } catch (RuntimeException e) { /* la ventana cambió: se reintenta */ }
            h.postDelayed(this, 900);
        }
    };

    @Override protected void onServiceConnected() { activo = this; }

    @Override public boolean onUnbind(android.content.Intent i) {
        activo = null;
        trabajando = false;
        h.removeCallbacks(ciclo);
        return super.onUnbind(i);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) { /* se trabaja por ciclo, no por eventos */ }

    @Override public void onInterrupt() { }

    /** La app llama aquí justo antes de abrir Ajustes. */
    void empezar() {
        desplazamientos = 0;
        ultimaPulsacion = 0;
        pulsados.clear();
        limite = SystemClock.elapsedRealtime() + DURACION;
        trabajando = true;
        h.removeCallbacks(ciclo);
        h.postDelayed(ciclo, 1500);
    }

    private void aviso(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    private void paso() {
        AccessibilityNodeInfo raiz = getRootInActiveWindow();
        if (raiz == null) return;
        if (raiz.getPackageName() == null || getPackageName().contentEquals(raiz.getPackageName())) return; // aún está nuestra app
        long ahora = SystemClock.elapsedRealtime();
        if (ahora - ultimaPulsacion < 1200) return; // dar tiempo a que cambie la pantalla

        // En orden de prioridad: lo que buscamos, y si no está, el camino hacia ello.
        AccessibilityNodeInfo n = buscar(raiz, REINICIAR);
        if (n != null) {
            // Llegamos: dejar resaltado "Reiniciar" y parar. El clic lo da la persona.
            n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            trabajando = false;
            aviso("Listo: pulsa Reiniciar");
            return;
        }

        AccessibilityNodeInfo[] camino = {buscar(raiz, ACERCA), buscar(raiz, SISTEMA), buscar(raiz, PREFERENCIAS)};
        String[] claves = {"acerca", "sistema", "preferencias"};
        for (int i = 0; i < camino.length; i++)
            if (camino[i] != null && pulsados.add(claves[i])) { pulsar(camino[i]); return; }

        // Nada a la vista: bajar en la lista.
        if (desplazamientos++ < 8) {
            AccessibilityNodeInfo lista = desplazable(raiz);
            if (lista != null) {
                lista.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
                ultimaPulsacion = ahora - 600;
            }
        }
    }

    private void pulsar(AccessibilityNodeInfo n) {
        ultimaPulsacion = SystemClock.elapsedRealtime();
        desplazamientos = 0;
        n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }

    /** Primer elemento pulsable (él o un padre) cuyo texto coincide. */
    private AccessibilityNodeInfo buscar(AccessibilityNodeInfo raiz, Pattern p) {
        List<AccessibilityNodeInfo> todos = new ArrayList<>();
        recorrer(raiz, todos, 0);
        for (AccessibilityNodeInfo n : todos) {
            CharSequence t = n.getText() != null ? n.getText() : n.getContentDescription();
            if (t == null || !p.matcher(t).matches()) continue;
            AccessibilityNodeInfo x = n;
            for (int i = 0; x != null && i < 6; i++, x = x.getParent())
                if (x.isClickable()) return x;
        }
        return null;
    }

    private AccessibilityNodeInfo desplazable(AccessibilityNodeInfo raiz) {
        List<AccessibilityNodeInfo> todos = new ArrayList<>();
        recorrer(raiz, todos, 0);
        for (AccessibilityNodeInfo n : todos) if (n.isScrollable()) return n;
        return null;
    }

    private void recorrer(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> salida, int prof) {
        if (n == null || prof > 25) return;
        salida.add(n);
        for (int i = 0; i < n.getChildCount(); i++) recorrer(n.getChild(i), salida, prof + 1);
    }
}
