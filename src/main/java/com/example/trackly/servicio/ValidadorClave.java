package com.example.trackly.servicio;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Política de contraseñas seguras de Trackly:
 * - Mínimo 8 caracteres y máximo 72 bytes UTF-8 (límite real de jBCrypt).
 * - Permite espacios normales (nunca se recortan), pero el espacio no cuenta como carácter especial.
 * - Exige al menos una mayúscula, una minúscula, un número y un carácter especial.
 * - Rechaza saltos de línea y caracteres de control.
 */
public final class ValidadorClave {

    public static final int LONGITUD_MINIMA = 8;
    public static final int MAX_BYTES_BCRYPT = 72;
    public static final String REGLA_RESUMEN =
            "Mínimo 8 caracteres, con mayúscula, minúscula, número y carácter especial (se permiten espacios).";

    private ValidadorClave() {
    }

    /** Devuelve true si la clave cumple todos los requisitos de seguridad. */
    public static boolean esValida(String clave) {
        return mensajeError(clave).isEmpty();
    }

    /**
     * Valida la clave y devuelve un mensaje claro con lo que falta,
     * o Optional.empty() si cumple todos los estándares.
     */
    public static Optional<String> mensajeError(String clave) {
        if (clave == null || clave.isEmpty()) {
            return Optional.of("Escribí una clave.");
        }

        boolean tieneMayuscula = false;
        boolean tieneMinuscula = false;
        boolean tieneNumero = false;
        boolean tieneEspecial = false;

        for (int i = 0; i < clave.length(); ) {
            int cp = clave.codePointAt(i);
            i += Character.charCount(cp);

            if (Character.isISOControl(cp) || ((Character.isWhitespace(cp) || Character.isSpaceChar(cp)) && cp != ' ')) {
                return Optional.of("La clave no puede tener saltos de línea ni caracteres de control (solo espacios normales).");
            }
            if (Character.isUpperCase(cp)) {
                tieneMayuscula = true;
            } else if (Character.isLowerCase(cp)) {
                tieneMinuscula = true;
            } else if (cp >= '0' && cp <= '9') {
                tieneNumero = true;
            } else if (!Character.isLetterOrDigit(cp) && !Character.isWhitespace(cp) && !Character.isSpaceChar(cp)) {
                tieneEspecial = true;
            }
        }

        if (clave.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES_BCRYPT) {
            return Optional.of("La clave es demasiado larga (máximo 72 bytes).");
        }

        List<String> faltantes = new ArrayList<>();
        if (clave.codePointCount(0, clave.length()) < LONGITUD_MINIMA) {
            faltantes.add("al menos 8 caracteres");
        }
        if (!tieneMayuscula) {
            faltantes.add("una letra mayúscula");
        }
        if (!tieneMinuscula) {
            faltantes.add("una letra minúscula");
        }
        if (!tieneNumero) {
            faltantes.add("un número");
        }
        if (!tieneEspecial) {
            faltantes.add("un carácter especial");
        }

        if (faltantes.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of("La clave debe incluir " + unirConY(faltantes) + ".");
    }

    private static String unirConY(List<String> elementos) {
        int n = elementos.size();
        if (n == 1) {
            return elementos.get(0);
        }
        if (n == 2) {
            return elementos.get(0) + " y " + elementos.get(1);
        }
        return String.join(", ", elementos.subList(0, n - 1)) + " y " + elementos.get(n - 1);
    }
}
