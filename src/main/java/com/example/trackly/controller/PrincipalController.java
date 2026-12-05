package com.example.trackly.controller;

import com.example.trackly.Moneda;
import com.example.trackly.Tema;
import com.example.trackly.TracklyApplication;
import com.example.trackly.dao.UsuarioDAO;
import com.example.trackly.database.Sesion;
import com.example.trackly.model.Usuario;
import com.example.trackly.servicio.ReporteMensual;
import com.example.trackly.servicio.ResumenMes;
import javafx.collections.FXCollections;
import net.sf.jasperreports.engine.JasperPrint;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextInputDialog;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;

public class PrincipalController {

    @FXML private Label lblUsuario;
    @FXML private ComboBox<Moneda.Divisa> cmbMoneda;
    @FXML private Button btnTasas;
    @FXML private Button btnTema;
    @FXML private Button btnReporte;
    @FXML private Button btnPresupuesto;
    @FXML private TabPane tabs;
    @FXML private Tab tabInicio;
    @FXML private Tab tabFinanzas;
    @FXML private Tab tabRecordatorios;
    @FXML private Tab tabHorario;
    @FXML private InicioController inicioController;   // fx:id="inicio" + "Controller"
    @FXML private FinanzasController finanzasController;
    @FXML private RecordatoriosController recordatoriosController;
    @FXML private HorarioController horarioController;

    @FXML
    private void initialize() {
        lblUsuario.setText(Sesion.getUsuario().getNombre());
        btnTema.setText(Tema.etiquetaBoton());
        cmbMoneda.setItems(FXCollections.observableArrayList(Moneda.Divisa.values()));
        cmbMoneda.setConverter(new StringConverter<>() {
            @Override
            public String toString(Moneda.Divisa d) {
                return d == null ? "" : d.etiquetaCombo();
            }

            @Override
            public Moneda.Divisa fromString(String s) {
                return null;
            }
        });
        cmbMoneda.setValue(Moneda.actual());
        // Cada pestaña vuelve a leer la base al abrirse, así se ve lo que se guardó en las otras
        // (un pago hecho en Recordatorios sale en Finanzas, una clase nueva sale en el combo, etc.)
        tabs.getSelectionModel().selectedItemProperty().addListener((obs, vieja, nueva) -> {
            if (nueva == tabInicio) {
                inicioController.recargar();
            } else if (nueva == tabFinanzas) {
                finanzasController.recargar();
            } else if (nueva == tabRecordatorios) {
                recordatoriosController.recargar();
            } else if (nueva == tabHorario) {
                horarioController.recargar();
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
            Tema.aplicar(alerta);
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
        String mostrado = Moneda.paraCampo(usuario.getPresupuestoMes());
        TextInputDialog dialogo = new TextInputDialog(mostrado);
        dialogo.setTitle("Presupuesto");
        dialogo.setHeaderText("Presupuesto del mes");
        dialogo.setContentText("Monto (" + Moneda.simbolo() + "):");
        Tema.aplicar(dialogo);
        String texto = dialogo.showAndWait().orElse(null);
        if (texto == null || texto.trim().equals(mostrado)) {
            return;   // le dio Cancelar o no cambió el monto (en $ o € la conversión ida y vuelta movería centavos)
        }
        BigDecimal nuevo = leerPresupuesto(texto);
        if (nuevo == null) {
            aviso(Alert.AlertType.WARNING, "El presupuesto tiene que ser un número mayor o igual a 0 (máximo "
                    + Moneda.formatear(Moneda.MAX_MONTO_BD) + ").");
            return;
        }

        boolean baja = nuevo.compareTo(usuario.getPresupuestoMes()) < 0;
        // Devuelve cuánto quedaría disponible este mes con el presupuesto nuevo.
        // Si baja y el mes quedaría en negativo, no se guarda.
        Task<BigDecimal> tarea = new Task<>() {
            @Override
            protected BigDecimal call() {
                BigDecimal quedaria = ResumenMes.disponibleDelMes(usuario.getId(), nuevo, YearMonth.now());
                if (!baja || quedaria.signum() >= 0) {
                    UsuarioDAO.actualizarPresupuesto(usuario.getId(), nuevo);
                }
                return quedaria;
            }
        };
        btnPresupuesto.setDisable(true);
        tarea.setOnSucceeded(e -> {
            btnPresupuesto.setDisable(false);
            BigDecimal quedaria = tarea.getValue();
            if (baja && quedaria.signum() < 0) {
                aviso(Alert.AlertType.WARNING, "No se cambió: con " + Moneda.formatear(nuevo)
                        + " este mes quedarías en " + Moneda.formatear(quedaria)
                        + ", porque ya está gastado o comprometido más que eso.");
                return;
            }
            usuario.setPresupuestoMes(nuevo);   // Sesion guarda el mismo objeto, así el Inicio usa el valor nuevo
            inicioController.recargar();
            aviso(Alert.AlertType.INFORMATION, "Presupuesto actualizado a " + Moneda.formatear(nuevo) + ".");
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

    /** Acepta "3000", "3,000" o "3000.50" en la moneda activa y lo devuelve convertido a C$ (NUMERIC(10,2)). */
    private BigDecimal leerPresupuesto(String texto) {
        try {
            BigDecimal visible = new BigDecimal(texto.trim().replace(",", ""));
            if (visible.signum() < 0) {
                return null;
            }
            BigDecimal enBase = Moneda.aBase(visible);
            return Moneda.esValidoEnBase(enBase, true) ? enBase : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @FXML
    private void cambiarMoneda() {
        Moneda.Divisa elegida = cmbMoneda.getValue();
        if (elegida == null || elegida == Moneda.actual()) {
            return;
        }
        Moneda.cambiar(elegida);
        refrescarMonedaEnPestanas();
    }

    @FXML
    private void editarTasas() {
        DialogoTasas.pedir(tabs.getScene().getWindow()).ifPresent(tasas -> {
            Moneda.actualizarTasas(tasas.usd(), tasas.eur());
            refrescarMonedaEnPestanas();
        });
    }

    private void refrescarMonedaEnPestanas() {
        inicioController.recargar();
        finanzasController.refrescarMoneda();
        recordatoriosController.refrescarMoneda();
        horarioController.refrescarMoneda();
    }

    private void aviso(Alert.AlertType tipo, String mensaje) {
        Alert alerta = new Alert(tipo, mensaje);
        alerta.setHeaderText(null);
        Tema.aplicar(alerta);
        alerta.showAndWait();
    }

    @FXML
    private void cambiarTema() {
        Tema.alternar();
        btnTema.setText(Tema.etiquetaBoton());
    }

    @FXML
    private void cerrarSesion() throws IOException {
        Sesion.cerrar();
        TracklyApplication.mostrar((Stage) tabs.getScene().getWindow(), "login.fxml", "Trackly");
    }
}
