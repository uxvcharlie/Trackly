package com.example.trackly.controller;

import com.example.trackly.Tema;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;
import javafx.util.converter.LocalDateStringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

// Diálogo con dos DatePicker (desde / hasta). Lo usa "Respaldar en la nube".
final class DialogoRango {

    record Rango(LocalDate desde, LocalDate hasta) {
    }

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private DialogoRango() {
    }

    static Optional<Rango> pedir(Window duena, String titulo, String explicacion, String textoBoton,
                                 LocalDate desde, LocalDate hasta) {
        DatePicker dpDesde = selector(desde);
        DatePicker dpHasta = selector(hasta);
        Label error = new Label();
        error.getStyleClass().add("mensaje");

        GridPane grilla = new GridPane();
        grilla.setHgap(10);
        grilla.setVgap(10);
        grilla.setPadding(new Insets(10));
        grilla.addRow(0, new Label("Desde:"), dpDesde);
        grilla.addRow(1, new Label("Hasta:"), dpHasta);
        grilla.add(error, 0, 2, 2, 1);

        Dialog<Rango> dialogo = new Dialog<>();
        dialogo.initOwner(duena);
        dialogo.setTitle(titulo);
        dialogo.setHeaderText(explicacion);
        ButtonType aceptar = new ButtonType(textoBoton, ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().addAll(aceptar, new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE));
        dialogo.getDialogPane().setContent(grilla);
        Tema.aplicar(dialogo);

        // no deja aceptar con fechas vacías o al revés
        Node botonAceptar = dialogo.getDialogPane().lookupButton(aceptar);
        botonAceptar.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            if (dpDesde.getValue() == null || dpHasta.getValue() == null) {
                error.setText("Elegí las dos fechas.");
                e.consume();
            } else if (dpDesde.getValue().isAfter(dpHasta.getValue())) {
                error.setText("\"Desde\" tiene que ser antes de \"Hasta\".");
                e.consume();
            }
        });
        dialogo.setResultConverter(b -> b == aceptar ? new Rango(dpDesde.getValue(), dpHasta.getValue()) : null);
        return dialogo.showAndWait();
    }

    private static DatePicker selector(LocalDate valor) {
        DatePicker dp = new DatePicker(valor);
        dp.setConverter(new LocalDateStringConverter(FORMATO, FORMATO));
        dp.setPromptText("dd/mm/aaaa");
        return dp;
    }
}
