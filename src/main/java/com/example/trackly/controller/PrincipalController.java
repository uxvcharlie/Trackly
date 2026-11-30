package com.example.trackly.controller;

import com.example.trackly.TracklyApplication;
import com.example.trackly.database.Sesion;
import com.example.trackly.model.Usuario;
import com.example.trackly.servicio.ReporteMensual;
import net.sf.jasperreports.engine.JasperPrint;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;

import java.io.IOException;

public class PrincipalController {

    @FXML private Label lblUsuario;
    @FXML private Button btnReporte;
    @FXML private TabPane tabs;
    @FXML private Tab tabInicio;
    @FXML private InicioController inicioController;   // fx:id="inicio" + "Controller"

    @FXML
    private void initialize() {
        lblUsuario.setText(Sesion.getUsuario().getNombre());
        // Al volver a la pestaña Inicio se recalcula con lo que se guardó en las otras
        tabInicio.setOnSelectionChanged(e -> {
            if (tabInicio.isSelected()) {
                inicioController.recargar();
            }
        });
    }

    /** Genera el reporte del mes y lo abre en el visor de Jasper. Llenarlo tarda, así que va en un Task. */
    @FXML
    private void generarReporte() {
        Usuario usuario = Sesion.getUsuario();
        Task<JasperPrint> tarea = new Task<>() {
            @Override
            protected JasperPrint call() throws Exception {
                return ReporteMensual.generar(usuario);
            }
        };
        btnReporte.setDisable(true);
        btnReporte.setText("Generando...");
        tarea.setOnSucceeded(e -> {
            terminarReporte();
            ReporteMensual.mostrar(tarea.getValue());
        });
        tarea.setOnFailed(e -> {
            terminarReporte();
            tarea.getException().printStackTrace();
            Alert alerta = new Alert(Alert.AlertType.ERROR, "No se pudo generar el reporte: "
                    + tarea.getException().getMessage());
            alerta.setHeaderText(null);
            alerta.showAndWait();
        });
        Thread hilo = new Thread(tarea);
        hilo.setDaemon(true);
        hilo.start();
    }

    private void terminarReporte() {
        btnReporte.setDisable(false);
        btnReporte.setText("Reporte PDF");
    }

    @FXML
    private void cerrarSesion() throws IOException {
        Sesion.cerrar();
        TracklyApplication.mostrar((Stage) tabs.getScene().getWindow(), "login.fxml", "Trackly");
    }
}
