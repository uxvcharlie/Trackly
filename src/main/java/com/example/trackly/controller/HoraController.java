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
 * - Al salir de la casilla completa con cero: "7" queda "07".
 * - Con las flechas arriba y abajo sube o baja (las horas de 1 en 1, los minutos de 5 en 5).
 */
public class HoraController {

    @FXML private TextField txtHoras;
    @FXML private TextField txtMinutos;
    @FXML private Label lblError;

    @FXML
    private void initialize() {
        prepararCasilla(txtHoras, 23, 1);
        prepararCasilla(txtMinutos, 59, 5);
        // al escribir la segunda cifra de la hora, pasa solo a los minutos
        txtHoras.textProperty().addListener((obs, viejo, nuevo) -> {
            if (nuevo.length() == 2 && txtHoras.isFocused() && enRango(nuevo, 23)) {
                txtMinutos.requestFocus();
                txtMinutos.selectAll();
            }
        });
    }

    private void prepararCasilla(TextField casilla, int maximo, int paso) {
        // filtro: solo dígitos y máximo 2 caracteres; lo demás ni se escribe
        casilla.setTextFormatter(new TextFormatter<String>(cambio ->
                cambio.getControlNewText().matches("\\d{0,2}") ? cambio : null));
        casilla.textProperty().addListener((obs, viejo, nuevo) -> revisar());
        casilla.focusedProperty().addListener((obs, tenia, tiene) -> {
            String t = casilla.getText();
            if (!tiene && t.length() == 1) {
                casilla.setText("0" + t);
            }
        });
        casilla.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.UP || e.getCode() == KeyCode.DOWN) {
                int actual = casilla.getText().isEmpty() ? 0 : Integer.parseInt(casilla.getText());
                int nuevo = actual + (e.getCode() == KeyCode.UP ? paso : -paso);
                if (nuevo > maximo) nuevo = 0;          // da la vuelta: 23 → 00
                if (nuevo < 0) nuevo = maximo + 1 - paso;
                casilla.setText(String.format("%02d", nuevo));
                e.consume();
            }
        });
    }

    /** Revisa lo escrito mientras se teclea y muestra el aviso en la misma pantalla. */
    private boolean revisar() {
        String h = txtHoras.getText();
        String m = txtMinutos.getText();
        String error = null;
        if (!h.isEmpty() && !enRango(h, 23)) {
            error = "La hora va de 00 a 23.";
        } else if (!m.isEmpty() && !enRango(m, 59)) {
            error = "Los minutos van de 00 a 59.";
        }
        marcar(txtHoras, !h.isEmpty() && !enRango(h, 23));
        marcar(txtMinutos, !m.isEmpty() && !enRango(m, 59));
        mostrarError(error);
        return error == null;
    }

    private static boolean enRango(String texto, int maximo) {
        return !texto.isEmpty() && Integer.parseInt(texto) <= maximo;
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

    /**
     * La hora escrita, o null si falta o está mal. Si falta, también lo avisa.
     * Las pantallas llaman a esto al darle Guardar.
     */
    public LocalTime getHora() {
        if (!revisar()) {
            return null;
        }
        if (txtHoras.getText().isEmpty() || txtMinutos.getText().isEmpty()) {
            mostrarError("Escribí la hora y los minutos.");
            marcar(txtHoras, txtHoras.getText().isEmpty());
            marcar(txtMinutos, txtMinutos.getText().isEmpty());
            return null;
        }
        return LocalTime.of(Integer.parseInt(txtHoras.getText()), Integer.parseInt(txtMinutos.getText()));
    }

    public void setHora(LocalTime hora) {
        txtHoras.setText(String.format("%02d", hora.getHour()));
        txtMinutos.setText(String.format("%02d", hora.getMinute()));
    }

    public void limpiar() {
        txtHoras.clear();
        txtMinutos.clear();
        marcar(txtHoras, false);
        marcar(txtMinutos, false);
        mostrarError(null);
    }

    /** Para que otra pantalla muestre un aviso suyo en este campo (por ejemplo "el fin va después del inicio"). */
    public void avisar(String texto) {
        marcar(txtHoras, true);
        marcar(txtMinutos, true);
        mostrarError(texto);
    }
}
