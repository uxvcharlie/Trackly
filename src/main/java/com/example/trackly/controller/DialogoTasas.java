package com.example.trackly.controller;

import com.example.trackly.Moneda;
import com.example.trackly.Tema;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.util.Optional;

// Diálogo para configurar las tasas de cambio (C$ por 1 USD y 1 EUR).
final class DialogoTasas {

    record Tasas(BigDecimal usd, BigDecimal eur) {
    }

    private DialogoTasas() {
    }

    static Optional<Tasas> pedir(Window duena) {
        TextField txtUsd = campoTasa(Moneda.tasaDe(Moneda.Divisa.USD));
        TextField txtEur = campoTasa(Moneda.tasaDe(Moneda.Divisa.EUR));

        Label ayuda = new Label("Los montos se guardan en C$ y se convierten al instante en toda la app y el reporte PDF.");
        ayuda.getStyleClass().add("ayuda");
        ayuda.setWrapText(true);
        ayuda.setMaxWidth(340);

        Label error = new Label();
        error.getStyleClass().add("mensaje");
        error.setWrapText(true);
        error.setMaxWidth(340);

        Button btnDefecto = new Button("Restaurar por defecto");
        btnDefecto.getStyleClass().addAll("btn-secundario", "btn-compacto");
        btnDefecto.setOnAction(e -> {
            txtUsd.setText(Moneda.TASA_DEFAULT_USD.toPlainString());
            txtEur.setText(Moneda.TASA_DEFAULT_EUR.toPlainString());
            marcarError(txtUsd, false);
            marcarError(txtEur, false);
            error.setText("");
        });

        txtUsd.textProperty().addListener((o, v, n) -> marcarError(txtUsd, false));
        txtEur.textProperty().addListener((o, v, n) -> marcarError(txtEur, false));

        GridPane grilla = new GridPane();
        grilla.setHgap(10);
        grilla.setVgap(10);
        grilla.setPadding(new Insets(10));
        grilla.addRow(0, new Label("1 USD ($) ="), txtUsd, new Label("C$"));
        grilla.addRow(1, new Label("1 EUR (€) ="), txtEur, new Label("C$"));
        grilla.add(ayuda, 0, 2, 3, 1);
        grilla.add(new HBox(btnDefecto), 0, 3, 3, 1);
        grilla.add(error, 0, 4, 3, 1);

        Dialog<Tasas> dialogo = new Dialog<>();
        dialogo.initOwner(duena);
        dialogo.setTitle("Tasas de cambio");
        dialogo.setHeaderText("Equivalencia en Córdobas (C$)");
        ButtonType guardar = new ButtonType("Guardar", ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().addAll(guardar, new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE));
        dialogo.getDialogPane().setContent(grilla);
        Tema.aplicar(dialogo);

        Node botonGuardar = dialogo.getDialogPane().lookupButton(guardar);
        botonGuardar.addEventFilter(ActionEvent.ACTION, e -> {
            BigDecimal usd = leerTasa(txtUsd);
            BigDecimal eur = leerTasa(txtEur);
            marcarError(txtUsd, usd == null);
            marcarError(txtEur, eur == null);
            if (usd == null || eur == null) {
                error.setText("Cada tasa tiene que ser un número mayor que 0 (máximo 9,999.9999).");
                e.consume();
            }
        });

        dialogo.setResultConverter(b -> b == guardar ? new Tasas(leerTasa(txtUsd), leerTasa(txtEur)) : null);
        return dialogo.showAndWait();
    }

    private static TextField campoTasa(BigDecimal valor) {
        TextField campo = new TextField(valor.toPlainString());
        campo.setPrefWidth(120);
        campo.getStyleClass().add("campo-num");
        return campo;
    }

    private static BigDecimal leerTasa(TextField campo) {
        try {
            BigDecimal valor = new BigDecimal(campo.getText().trim().replace(",", ""));
            if (valor.setScale(4, java.math.RoundingMode.HALF_UP).signum() <= 0 || valor.compareTo(Moneda.MAX_TASA) > 0) {
                return null;
            }
            return valor;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void marcarError(TextField campo, boolean mal) {
        campo.getStyleClass().remove("campo-error");
        if (mal) {
            campo.getStyleClass().add("campo-error");
        }
    }
}
