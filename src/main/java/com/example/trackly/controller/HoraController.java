package com.example.trackly.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.input.KeyCode;

import java.time.LocalTime;

/**
 * Controlador de hora.fxml: un campo de hora en formato 24 h con su propia validación.
 * Lo usan Recordatorios (la hora del aviso) y Horario (inicio y fin de la clase).
 *
 * Qué valida:
 * - Solo deja escribir números, y como mucho dos por casilla.
 * - Horas de 00 a 23 y minutos de 00 a 59. Si se pasa, el campo se marca en rojo y sale el aviso.
 * - Al salir de la casilla (o al guardar) completa con cero: "7" queda "07".
 * - Con las flechas arriba y abajo sube o baja (horas de 1 en 1, minutos de 5 en 5), corrigiendo valores fuera de rango.
 */
public class HoraController {

    @FXML private TextField txtHoras;
    @FXML private TextField txtMinutos;
    @FXML private Label lblError;

    private Runnable alCambiar;
    private boolean notificando;

    @FXML
    private void initialize() {
        prepararCasilla(txtHoras, 23, 1);
        prepararCasilla(txtMinutos, 59, 5);
        // al escribir la segunda cifra válida de la hora, pasa solo a los minutos
        txtHoras.textProperty().addListener((obs, viejo, nuevo) -> {
            if (nuevo.length() == 2 && txtHoras.isFocused() && enRango(nuevo, 23)) {
                txtMinutos.requestFocus();
                txtMinutos.selectAll();
            }
        });
    }

    /** Registra un aviso que corre cada vez que cambia la hora o los minutos (ej. validar fin > inicio). */
    public void setAlCambiar(Runnable accion) {
        this.alCambiar = accion;
    }

    /** Validación pura de hora (00..23) y minutos (00..59). Devuelve null si falta o está fuera de rango. */
    public static LocalTime validar(String horas, String minutos) {
        if (horas == null || minutos == null
                || !horas.matches("\\d{1,2}") || !minutos.matches("\\d{1,2}")) {
            return null;
        }
        int h = Integer.parseInt(horas);
        int m = Integer.parseInt(minutos);
        if (h < 0 || h > 23 || m < 0 || m > 59) {
            return null;
        }
        return LocalTime.of(h, m);
    }

    /** Calcula el siguiente valor con flecha arriba/abajo, corrigiendo primero si el texto estaba fuera de rango. */
    static int siguienteValor(int actual, int maximo, int paso, boolean subir) {
        if (actual > maximo) {
            return subir ? 0 : maximo;
        }
        if (actual < 0) {
            return subir ? 0 : maximo + 1 - paso;
        }
        int nuevo = actual + (subir ? paso : -paso);
        if (nuevo > maximo) {
            return 0;
        }
        if (nuevo < 0) {
            return maximo + 1 - paso;
        }
        return nuevo;
    }

    private void prepararCasilla(TextField casilla, int maximo, int paso) {
        // filtro: solo dígitos ASCII y máximo 2 caracteres; letras o signos ni se escriben
        casilla.setTextFormatter(new TextFormatter<String>(cambio ->
                cambio.getControlNewText().matches("[0-9]{0,2}") ? cambio : null));
        casilla.textProperty().addListener((obs, viejo, nuevo) -> revisar(true));
        casilla.focusedProperty().addListener((obs, tenia, tiene) -> {
            String t = casilla.getText();
            if (!tiene && t.length() == 1) {
                casilla.setText("0" + t);
            }
        });
        casilla.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.UP || e.getCode() == KeyCode.DOWN) {
                int actual = casilla.getText().isEmpty() ? 0 : Integer.parseInt(casilla.getText());
                int nuevo = siguienteValor(actual, maximo, paso, e.getCode() == KeyCode.UP);
                casilla.setText(String.format("%02d", nuevo));
                e.consume();
            }
        });
    }

    /** Revisa lo escrito mientras se teclea y muestra el aviso en la misma pantalla. */
    private boolean revisar(boolean avisarCambio) {
        String h = txtHoras.getText();
        String m = txtMinutos.getText();
        boolean hMal = !h.isEmpty() && !enRango(h, 23);
        boolean mMal = !m.isEmpty() && !enRango(m, 59);
        String error = null;
        if (hMal && mMal) {
            error = "Hora 00–23 y minutos 00–59.";
        } else if (hMal) {
            error = "La hora va de 00 a 23.";
        } else if (mMal) {
            error = "Los minutos van de 00 a 59.";
        }
        marcar(txtHoras, hMal);
        marcar(txtMinutos, mMal);
        mostrarError(error);
        if (avisarCambio && alCambiar != null && !notificando) {
            notificando = true;
            try {
                alCambiar.run();
            } finally {
                notificando = false;
            }
        }
        return error == null;
    }

    private static boolean enRango(String texto, int maximo) {
        return texto != null && texto.matches("[0-9]{1,2}") && Integer.parseInt(texto) <= maximo;
    }

    private static void marcar(TextField casilla, boolean mal) {
        casilla.getStyleClass().remove("campo-error");
        if (mal) {
            casilla.getStyleClass().add("campo-error");
        }
    }

    private void mostrarError(String texto) {
        lblError.setText(texto == null ? "" : texto);
        lblError.setVisible(texto != null);
        lblError.setManaged(texto != null);
    }

    /** Devuelve la hora solo si ambas casillas están completas y en rango, sin marcar vacíos. */
    public LocalTime leerSiCompleta() {
        return validar(txtHoras.getText(), txtMinutos.getText());
    }

    /** Limpia un aviso externo (ej. rango de clases) y conserva cualquier error propio del campo. */
    public void limpiarAvisoExterno() {
        revisar(false);
    }

    /**
     * La hora escrita, o null si falta o está mal. Si falta, también lo avisa.
     * Las pantallas llaman a esto al darle Guardar.
     */
    public LocalTime getHora() {
        if (!revisar(false)) {
            return null;
        }
        if (txtHoras.getText().isEmpty() || txtMinutos.getText().isEmpty()) {
            mostrarError("Escribí la hora y los minutos.");
            marcar(txtHoras, txtHoras.getText().isEmpty());
            marcar(txtMinutos, txtMinutos.getText().isEmpty());
            return null;
        }
        LocalTime hora = validar(txtHoras.getText(), txtMinutos.getText());
        if (hora == null) {
            return null;
        }
        if (txtHoras.getText().length() == 1) {
            notificando = true;
            try {
                txtHoras.setText(String.format("%02d", hora.getHour()));
            } finally {
                notificando = false;
            }
        }
        if (txtMinutos.getText().length() == 1) {
            notificando = true;
            try {
                txtMinutos.setText(String.format("%02d", hora.getMinute()));
            } finally {
                notificando = false;
            }
        }
        return hora;
    }

    /** Lleva el foco a la casilla con error (horas primero, si está vacía o fuera de rango). */
    public void enfocarError() {
        if (txtHoras.getText().isEmpty() || !enRango(txtHoras.getText(), 23)) {
            txtHoras.requestFocus();
            txtHoras.selectAll();
        } else {
            txtMinutos.requestFocus();
            txtMinutos.selectAll();
        }
    }

    public void setHora(LocalTime hora) {
        notificando = true;
        try {
            txtHoras.setText(String.format("%02d", hora.getHour()));
            txtMinutos.setText(String.format("%02d", hora.getMinute()));
            revisar(false);
        } finally {
            notificando = false;
        }
    }

    public void limpiar() {
        notificando = true;
        try {
            txtHoras.clear();
            txtMinutos.clear();
            marcar(txtHoras, false);
            marcar(txtMinutos, false);
            mostrarError(null);
        } finally {
            notificando = false;
        }
    }

    /** Para que otra pantalla muestre un aviso suyo en este campo (por ejemplo "el fin va después del inicio"). */
    public void avisar(String texto) {
        marcar(txtHoras, true);
        marcar(txtMinutos, true);
        mostrarError(texto);
    }
}
