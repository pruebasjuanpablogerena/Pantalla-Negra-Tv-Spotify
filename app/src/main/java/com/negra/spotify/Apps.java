package com.negra.spotify;

import android.content.Context;
import java.util.*;

/** Lista de apps que activan la pantalla negra (se guarda en las preferencias). */
public class Apps {
    static final String CLAVE = "apps";
    static final String PREDETERMINADA = "com.spotify";

    /** Apps de música/radio conocidas: paquete -> nombre. Se muestran primero en el selector. */
    static final Map<String, String> CONOCIDAS = new LinkedHashMap<>();
    static {
        CONOCIDAS.put("com.spotify", "Spotify");
        CONOCIDAS.put("com.google.android.youtube.tvmusic", "YouTube Music");
        CONOCIDAS.put("com.google.android.youtube.tv", "YouTube");
        CONOCIDAS.put("com.google.android.apps.youtube.music", "YouTube Music");
        CONOCIDAS.put("com.amazon.mp3", "Amazon Music");
        CONOCIDAS.put("deezer.android", "Deezer");
        CONOCIDAS.put("com.aspiro.tidal", "TIDAL");
        CONOCIDAS.put("com.apple.android.music", "Apple Music");
        CONOCIDAS.put("com.soundcloud.android", "SoundCloud");
        CONOCIDAS.put("tunein.player", "TuneIn Radio");
        CONOCIDAS.put("radio.fm", "Radio FM");
        CONOCIDAS.put("com.streema.simpleradio", "Simple Radio");
        CONOCIDAS.put("com.pandora.android", "Pandora");
        CONOCIDAS.put("org.videolan.vlc", "VLC");
    }

    static Set<String> leer(Context c) {
        Set<String> s = c.getSharedPreferences("cfg", 0).getStringSet(CLAVE, null);
        if (s == null) return new TreeSet<>(Collections.singleton(PREDETERMINADA));
        return new TreeSet<>(s);
    }

    static void guardar(Context c, Set<String> s) {
        c.getSharedPreferences("cfg", 0).edit().putStringSet(CLAVE, new HashSet<>(s)).apply();
    }

    /** true si el paquete coincide con alguna app elegida. */
    static boolean coincide(Set<String> s, String paquete) {
        if (paquete == null || paquete.isEmpty()) return false;
        for (String x : s) if (paquete.equals(x) || paquete.startsWith(x + ".")) return true;
        return false;
    }

    static String nombreConocido(String paquete) {
        for (Map.Entry<String, String> e : CONOCIDAS.entrySet())
            if (paquete.equals(e.getKey()) || paquete.startsWith(e.getKey() + ".")) return e.getValue();
        return null;
    }
}
