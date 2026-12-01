package com.example.trackly.controller;

import javafx.scene.control.OverrunStyle;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.Tooltip;
import javafx.util.Callback;
import javafx.util.Duration;

// Celdas de texto que no se pierden: si el texto no cabe se corta con "…"
// y al pasar el mouse aparece completo en un tooltip.
final class Celdas {

    private Celdas() {
    }

    static <S> Callback<TableColumn<S, String>, TableCell<S, String>> conTooltip() {
        return columna -> new TableCell<>() {
            private final Tooltip ayuda = new Tooltip();

            {
                setTextOverrun(OverrunStyle.ELLIPSIS);
                ayuda.setShowDelay(Duration.millis(300));
                ayuda.setWrapText(true);
                ayuda.setMaxWidth(380);
            }

            @Override
            protected void updateItem(String texto, boolean vacia) {
                super.updateItem(texto, vacia);
                if (vacia || texto == null || texto.isBlank() || texto.equals("—")) {
                    setText(vacia ? null : texto);
                    setTooltip(null);
                } else {
                    setText(texto);
                    ayuda.setText(texto);
                    setTooltip(ayuda);
                }
            }
        };
    }
}
