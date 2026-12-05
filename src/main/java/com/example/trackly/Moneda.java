package com.example.trackly;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.prefs.Preferences;

/**
 * Gestor de moneda y conversión de Trackly.
 * La base de datos y Supabase siempre guardan los montos en Córdobas (C$),
 * y esta clase convierte y formatea al instante para NIO (C$), USD ($) y EUR (€).
 */
public final class Moneda {

    public enum Divisa {
        NIO("C$", "Córdobas"),
        USD("$", "Dólares"),
        EUR("€", "Euros");

        private final String simbolo;
        private final String nombre;

        Divisa(String simbolo, String nombre) {
            this.simbolo = simbolo;
            this.nombre = nombre;
        }

        public String simbolo() {
            return simbolo;
        }

        public String nombre() {
            return nombre;
        }

        public String etiquetaCombo() {
            return nombre + " (" + simbolo + ")";
        }
    }

    public static final BigDecimal TASA_DEFAULT_USD = new BigDecimal("36.62");
    public static final BigDecimal TASA_DEFAULT_EUR = new BigDecimal("39.80");
    public static final BigDecimal MAX_MONTO_BD = new BigDecimal("99999999.99");
    public static final BigDecimal MAX_TASA = new BigDecimal("9999.9999");

    private static final String CLAVE_MONEDA = "moneda";
    private static final String CLAVE_TASA_USD = "tasa_USD";
    private static final String CLAVE_TASA_EUR = "tasa_EUR";

    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();

    private static Divisa actual = cargarMoneda();
    private static BigDecimal tasaUsd = cargarTasa(CLAVE_TASA_USD, TASA_DEFAULT_USD);
    private static BigDecimal tasaEur = cargarTasa(CLAVE_TASA_EUR, TASA_DEFAULT_EUR);

    private Moneda() {
    }

    public static Divisa actual() {
        return actual;
    }

    public static String simbolo() {
        return actual.simbolo();
    }

    public static BigDecimal tasaActual() {
        return tasaDe(actual);
    }

    public static BigDecimal tasaDe(Divisa divisa) {
        if (divisa == null || divisa == Divisa.NIO) {
            return BigDecimal.ONE;
        }
        return divisa == Divisa.USD ? tasaUsd : tasaEur;
    }

    public static void cambiar(Divisa divisa) {
        Divisa destino = (divisa == null) ? Divisa.NIO : divisa;
        actual = destino;
        guardarPreferencia(CLAVE_MONEDA, destino.name());
        notificar();
    }

    public static void actualizarTasas(BigDecimal nuevaUsd, BigDecimal nuevaEur) {
        validarTasa(nuevaUsd, "USD");
        validarTasa(nuevaEur, "EUR");
        tasaUsd = normalizarTasa(nuevaUsd);
        tasaEur = normalizarTasa(nuevaEur);
        guardarPreferencia(CLAVE_TASA_USD, tasaUsd.toPlainString());
        guardarPreferencia(CLAVE_TASA_EUR, tasaEur.toPlainString());
        notificar();
    }

    public static void restaurarTasasPorDefecto() {
        actualizarTasas(TASA_DEFAULT_USD, TASA_DEFAULT_EUR);
    }

    /** Convierte un monto guardado en BD (Córdobas C$) a la moneda activa para mostrarlo. */
    public static BigDecimal desdeBase(BigDecimal montoBase) {
        if (montoBase == null) {
            return null;
        }
        if (actual == Divisa.NIO) {
            return montoBase.setScale(2, RoundingMode.HALF_UP);
        }
        return montoBase.divide(tasaActual(), 2, RoundingMode.HALF_UP);
    }

    /** Convierte un monto ingresado en la moneda activa a Córdobas (C$) para guardarlo o filtrar en BD. */
    public static BigDecimal aBase(BigDecimal montoVisible) {
        if (montoVisible == null) {
            return null;
        }
        if (actual == Divisa.NIO) {
            return montoVisible.setScale(2, RoundingMode.HALF_UP);
        }
        return montoVisible.multiply(tasaActual()).setScale(2, RoundingMode.HALF_UP);
    }

    /** Revisa que el monto ya convertido a C$ entre en NUMERIC(10,2) de PostgreSQL. */
    public static boolean esValidoEnBase(BigDecimal montoBase, boolean permiteCero) {
        if (montoBase == null) {
            return false;
        }
        boolean signoOk = permiteCero ? montoBase.signum() >= 0 : montoBase.signum() > 0;
        return signoOk && montoBase.compareTo(MAX_MONTO_BD) <= 0;
    }

    /** Formatea con separador de miles y 2 decimales en la moneda activa (sin símbolo). */
    public static String formatearNumero(BigDecimal montoBase) {
        if (montoBase == null) {
            return "";
        }
        DecimalFormat formato = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        return formato.format(desdeBase(montoBase));
    }

    /** Formatea con símbolo de moneda activa, separador de miles y 2 decimales (ej. "$ 125.50"). */
    public static String formatear(BigDecimal montoBase) {
        if (montoBase == null) {
            return "";
        }
        return simbolo() + " " + formatearNumero(montoBase);
    }

    /** Valor decimal limpio (sin comas ni símbolo) para rellenar un TextField. */
    public static String paraCampo(BigDecimal montoBase) {
        if (montoBase == null) {
            return "";
        }
        return desdeBase(montoBase).toPlainString();
    }

    /**
     * Pasa lo que el usuario escribió en un campo de monto de la moneda anterior a la activa,
     * para que al cambiar de moneda con el formulario a medias no se guarde otra cantidad.
     * Si el texto no es un número se deja igual.
     */
    public static String convertirCampo(String texto, BigDecimal tasaAnterior) {
        if (texto == null || texto.isBlank() || tasaAnterior == null) {
            return texto;
        }
        try {
            BigDecimal escrito = new BigDecimal(texto.trim().replace(",", ""));
            BigDecimal base = escrito.multiply(tasaAnterior);
            return base.divide(tasaActual(), 2, RoundingMode.HALF_UP).toPlainString();
        } catch (NumberFormatException e) {
            return texto;
        }
    }

    public static void agregarListener(Runnable listener) {
        if (listener != null) {
            LISTENERS.add(listener);
        }
    }

    public static void quitarListener(Runnable listener) {
        if (listener != null) {
            LISTENERS.remove(listener);
        }
    }

    private static void notificar() {
        for (Runnable listener : LISTENERS) {
            listener.run();
        }
    }

    private static void validarTasa(BigDecimal tasa, String codigo) {
        // Se revisa ya redondeada a 4 decimales: 0.00004 quedaría en 0 y los montos dividirían entre cero.
        if (tasa == null || tasa.setScale(4, RoundingMode.HALF_UP).signum() <= 0 || tasa.compareTo(MAX_TASA) > 0) {
            throw new IllegalArgumentException("La tasa de " + codigo + " debe ser de 0.0001 a 9,999.9999.");
        }
    }

    private static BigDecimal normalizarTasa(BigDecimal tasa) {
        BigDecimal recortada = tasa.setScale(4, RoundingMode.HALF_UP).stripTrailingZeros();
        return recortada.scale() < 2 ? recortada.setScale(2, RoundingMode.HALF_UP) : recortada;
    }

    private static Divisa cargarMoneda() {
        try {
            String guardado = Preferences.userNodeForPackage(TracklyApplication.class).get(CLAVE_MONEDA, Divisa.NIO.name());
            return Divisa.valueOf(guardado.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException e) {
            return Divisa.NIO;
        }
    }

    private static BigDecimal cargarTasa(String clave, BigDecimal defecto) {
        try {
            String guardado = Preferences.userNodeForPackage(TracklyApplication.class).get(clave, defecto.toPlainString());
            BigDecimal valor = new BigDecimal(guardado.trim());
            if (valor.signum() > 0 && valor.compareTo(MAX_TASA) <= 0) {
                return normalizarTasa(valor);
            }
            return defecto;
        } catch (RuntimeException e) {
            return defecto;
        }
    }

    private static void guardarPreferencia(String clave, String valor) {
        try {
            Preferences.userNodeForPackage(TracklyApplication.class).put(clave, valor);
        } catch (RuntimeException ignored) {
            // Si el entorno restringe Preferences, el cambio igual funciona durante la sesión.
        }
    }
}
