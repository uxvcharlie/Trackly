package com.example.trackly.controller;

import com.example.trackly.TracklyApplication;
import com.example.trackly.dao.UsuarioDAO;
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
import javafx.scene.control.TextInputDialog;
import javafx.stage.Stage;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class PrincipalController {

    @FXML private Label lblUsuario;
    @FXML private Button btnReporte;
    @FXML private Button btnPresupuesto;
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

    /** Pide el nuevo presupuesto del mes, lo guarda y recalcula el Inicio con ese valor. */
    @FXML
    private void cambiarPresupuesto() {
        Usuario usuario = Sesion.getUsuario();
        TextInputDialog dialogo = new TextInputDialog(usuario.getPresupuestoMes().toPlainString());
        dialogo.setTitle("Presupuesto");
        dialogo.setHeaderText("Presupuesto del mes");
        dialogo.setContentText("Monto (C$):");
        String texto = dialogo.showAndWait().orElse(null);
        if (texto == null) {
            return;   // le dio Cancelar
        }
        BigDecimal nuevo = leerPresupuesto(texto);
        if (nuevo == null) {
            aviso(Alert.AlertType.WARNING, "El presupuesto tiene que ser un número mayor o igual a 0 (máximo 99,999,999.99).");
            return;
        }

        Task<Integer> tarea = new Task<>() {
            @Override
            protected Integer call() {
                return UsuarioDAO.actualizarPresupuesto(usuario.getId(), nuevo);
            }
        };
        btnPresupuesto.setDisable(true);
        tarea.setOnSucceeded(e -> {
            btnPresupuesto.setDisable(false);
            usuario.setPresupuestoMes(nuevo);   // Sesion guarda el mismo objeto, así el Inicio usa el valor nuevo
            inicioController.recargar();
            aviso(Alert.AlertType.INFORMATION, "Presupuesto actualizado a C$ " + nuevo.toPlainString() + ".");
        });
        tarea.setOnFailed(e -> {
            btnPresupuesto.setDisable(false);
            tarea.getException().printStackTrace();
            aviso(Alert.AlertType.ERROR, "No se pudo guardar el presupuesto.");
        });
        Thread hilo = new Thread(tarea);
        hilo.setDaemon(true);
        hilo.start();
    }

    /** Acepta "3000", "3,000" o "3000.50". Devuelve null si no es un monto válido para NUMERIC(10,2). */
    private BigDecimal leerPresupuesto(String texto) {
        try {
            BigDecimal monto = new BigDecimal(texto.trim().replace(",", "")).setScale(2, RoundingMode.HALF_UP);
            if (monto.signum() < 0 || monto.compareTo(new BigDecimal("99999999.99")) > 0) {
                return null;
            }
            return monto;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void aviso(Alert.AlertType tipo, String mensaje) {
        Alert alerta = new Alert(tipo, mensaje);
        alerta.setHeaderText(null);
        alerta.showAndWait();
    }

    @FXML
    private void cerrarSesion() throws IOException {
        Sesion.cerrar();
        TracklyApplication.mostrar((Stage) tabs.getScene().getWindow(), "login.fxml", "Trackly");
    }
}
