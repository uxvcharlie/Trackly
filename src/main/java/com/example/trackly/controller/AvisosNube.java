package com.example.trackly.controller;

import com.example.trackly.Tema;
import com.example.trackly.servicio.web.SupabaseException;
import javafx.scene.control.Alert;

// Traduce los errores de Supabase a algo que el usuario entienda.
// Lo usan Finanzas (Respaldar) y la ventana Consultar respaldo.
final class AvisosNube {

    private AvisosNube() {
    }

    static void mostrarError(Throwable error) {
        String texto;
        if (error instanceof SupabaseException se) {
            texto = switch (se.getCodigo()) {
                case SupabaseException.SIN_CONFIGURAR ->
                        "Falta configurar Supabase: poné SUPABASE_URL y SUPABASE_KEY en el archivo .env del proyecto.";
                case SupabaseException.SIN_CONEXION ->
                        "No se pudo conectar con Supabase. Revisá el internet o la SUPABASE_URL.";
                case 401 -> "Supabase rechazó la key (código 401). Revisá SUPABASE_KEY.";
                case 404 -> "No existe la tabla en Supabase (código 404). Corré supabase/respaldo.sql.";
                default -> "Supabase respondió con el código " + se.getCodigo() + ".";
            };
        } else {
            texto = "No se pudo completar la operación con la nube.";
        }
        if (error != null) {
            error.printStackTrace();
        }
        Alert alerta = new Alert(Alert.AlertType.ERROR, texto);
        alerta.setTitle("Respaldo en la nube");
        alerta.setHeaderText(null);
        Tema.aplicar(alerta);
        alerta.showAndWait();
    }
}
