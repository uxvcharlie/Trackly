package com.example.trackly;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.text.Font;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.prefs.Preferences;

/**
 * Gestor central de apariencia y tipografía de Trackly.
 * Alterna en vivo entre Modo Oscuro (Grafito & Vino) y Modo Claro (Crema & Vino)
 * en todas las ventanas y diálogos abiertos, y recuerda la elección entre sesiones.
 */
public final class Tema {

    public enum Modo { OSCURO, CLARO }

    public static final String CLASE_CLARO = "tema-claro";

    private static final String CLAVE_PREF = "tema";
    private static final List<String> FUENTES = List.of(
            "fonts/Fraunces-SemiBold.ttf",
            "fonts/IBMPlexSans-Regular.ttf",
            "fonts/IBMPlexSans-Bold.ttf",
            "fonts/IBMPlexMono-Regular.ttf",
            "fonts/IBMPlexMono-Bold.ttf"
    );

    private static final Map<Scene, Boolean> ESCENAS = Collections.synchronizedMap(new WeakHashMap<>());
    private static boolean fuentesCargadas = false;
    private static Modo actual = cargarPreferencia();

    private Tema() {
    }

    /** Carga una sola vez las fuentes empaquetadas (Fraunces SemiBold, IBM Plex Sans e IBM Plex Mono). */
    public static synchronized void cargarFuentes() {
        if (fuentesCargadas) {
            return;
        }
        for (String ruta : FUENTES) {
            try (InputStream in = TracklyApplication.class.getResourceAsStream(ruta)) {
                if (in != null) {
                    Font.loadFont(in, 14);
                }
            } catch (IOException ignored) {
                // Si una fuente no pudiera leerse, JavaFX usa la fuente del sistema sin detener la app.
            }
        }
        fuentesCargadas = true;
    }

    public static Modo actual() {
        return actual;
    }

    public static boolean esClaro() {
        return actual == Modo.CLARO;
    }

    /** Texto para el botón de cambio de tema (indica al modo al que va a cambiar). */
    public static String etiquetaBoton() {
        return esClaro() ? "Modo oscuro" : "Modo claro";
    }

    /** Aplica la hoja de estilos y el tema activo a una escena, y la registra para cambios en vivo. */
    public static void aplicar(Scene escena) {
        if (escena == null) {
            return;
        }
        cargarFuentes();
        String css = urlCss();
        if (!escena.getStylesheets().contains(css)) {
            escena.getStylesheets().add(css);
        }
        sincronizar(escena.getRoot());
        ESCENAS.put(escena, Boolean.TRUE);
    }

    /** Aplica la hoja de estilos y el tema activo a cualquier Alert, Dialog o TextInputDialog. */
    public static void aplicar(Dialog<?> dialogo) {
        if (dialogo == null) {
            return;
        }
        cargarFuentes();
        DialogPane panel = dialogo.getDialogPane();
        String css = urlCss();
        if (!panel.getStylesheets().contains(css)) {
            panel.getStylesheets().add(css);
        }
        sincronizar(panel);
    }

    /** Alterna entre oscuro y claro, guarda la preferencia y actualiza al instante todas las ventanas. */
    public static Modo alternar() {
        fijar(esClaro() ? Modo.OSCURO : Modo.CLARO);
        return actual;
    }

    /** Establece un tema concreto, lo persiste y actualiza todas las ventanas activas. */
    public static void fijar(Modo modo) {
        actual = (modo == null) ? Modo.OSCURO : modo;
        guardarPreferencia(actual);
        synchronized (ESCENAS) {
            for (Scene escena : ESCENAS.keySet()) {
                if (escena != null) {
                    sincronizar(escena.getRoot());
                }
            }
        }
    }

    private static void sincronizar(Parent raiz) {
        if (raiz == null) {
            return;
        }
        List<String> clases = raiz.getStyleClass();
        if (esClaro()) {
            if (!clases.contains(CLASE_CLARO)) {
                clases.add(CLASE_CLARO);
            }
        } else {
            clases.remove(CLASE_CLARO);
        }
    }

    private static String urlCss() {
        return TracklyApplication.class.getResource("trackly.css").toExternalForm();
    }

    private static Modo cargarPreferencia() {
        try {
            String guardado = Preferences.userNodeForPackage(TracklyApplication.class).get(CLAVE_PREF, "oscuro");
            return "claro".equalsIgnoreCase(guardado) ? Modo.CLARO : Modo.OSCURO;
        } catch (RuntimeException e) {
            return Modo.OSCURO;
        }
    }

    private static void guardarPreferencia(Modo modo) {
        try {
            Preferences.userNodeForPackage(TracklyApplication.class)
                    .put(CLAVE_PREF, modo == Modo.CLARO ? "claro" : "oscuro");
        } catch (RuntimeException ignored) {
            // Si el entorno restringe Preferences, el cambio igual funciona durante la sesión.
        }
    }
}
