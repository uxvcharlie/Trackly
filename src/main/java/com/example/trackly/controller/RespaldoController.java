package com.example.trackly.controller;

import com.example.trackly.model.Usuario;
import com.example.trackly.servicio.web.MovimientoNube;
import com.example.trackly.servicio.web.RespaldoNube;
import com.example.trackly.servicio.web.SupabaseCliente;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;
import javafx.util.converter.LocalDateStringConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;

// Ventana "Consultar respaldo": trae de Supabase (GET) los movimientos entre dos fechas.
public class RespaldoController {

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @FXML private DatePicker dpDesde;
    @FXML private DatePicker dpHasta;
    @FXML private Button btnConsultar;
    @FXML private TableView<MovimientoNube> tblRespaldo;
    @FXML private TableColumn<MovimientoNube, LocalDate> colFecha;
    @FXML private TableColumn<MovimientoNube, String> colTipo;
    @FXML private TableColumn<MovimientoNube, String> colCategoria;
    @FXML private TableColumn<MovimientoNube, String> colNota;
    @FXML private TableColumn<MovimientoNube, BigDecimal> colMonto;
    @FXML private Label lblResumen;

    private Usuario usuario;

    @FXML
    private void initialize() {
        // Fecha y monto guardan el valor real (LocalDate y BigDecimal) para que al ordenar
        // por la columna se ordene bien; solo se le da formato al dibujar la celda
        colFecha.setCellValueFactory(c -> new SimpleObjectProperty<>(LocalDate.parse(c.getValue().fecha())));
        colFecha.setCellFactory(columna -> celdaConFormato(f -> f.format(FORMATO_FECHA)));
        colTipo.setCellValueFactory(c ->
                new SimpleStringProperty("GASTO".equals(c.getValue().tipo()) ? "Gasto" : "Ingreso"));
        colCategoria.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().categoria()));
        colNota.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().nota() == null ? "" : c.getValue().nota()));
        colMonto.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().monto()));
        colMonto.setCellFactory(columna -> celdaConFormato(m -> m.setScale(2, RoundingMode.HALF_UP).toPlainString()));
        tblRespaldo.setPlaceholder(new Label("No hay nada respaldado entre esas fechas."));
        // las fechas se escriben y se ven como 01/11/2026, sin importar el idioma de la PC
        StringConverter<LocalDate> formato = new LocalDateStringConverter(FORMATO_FECHA, FORMATO_FECHA);
        dpDesde.setConverter(formato);
        dpHasta.setConverter(formato);
        dpDesde.setPromptText("dd/mm/aaaa");
        dpHasta.setPromptText("dd/mm/aaaa");
    }

    /** Lo llama Finanzas al abrir la ventana: de quién es el respaldo y el rango con el que arranca. */
    public void iniciar(Usuario usuario, LocalDate desde, LocalDate hasta) {
        this.usuario = usuario;
        dpDesde.setValue(desde);
        dpHasta.setValue(hasta);
        consultar();
    }

    @FXML
    private void consultar() {
        LocalDate desde = dpDesde.getValue();
        LocalDate hasta = dpHasta.getValue();
        if (desde == null || hasta == null) {
            lblResumen.setText("Elegí las dos fechas.");
            return;
        }
        if (desde.isAfter(hasta)) {
            lblResumen.setText("La fecha \"Desde\" tiene que ser antes de \"Hasta\".");
            return;
        }

        // la red va en otro hilo para que la ventana no se congele
        Task<List<MovimientoNube>> tarea = new Task<>() {
            @Override
            protected List<MovimientoNube> call() {
                return new RespaldoNube(SupabaseCliente.desdeEntorno()).traerRango(usuario, desde, hasta);
            }
        };
        btnConsultar.setDisable(true);
        lblResumen.setText("Consultando Supabase...");
        tarea.setOnSucceeded(e -> {
            btnConsultar.setDisable(false);
            mostrar(tarea.getValue(), desde, hasta);
        });
        tarea.setOnFailed(e -> {
            btnConsultar.setDisable(false);
            lblResumen.setText("");
            AvisosNube.mostrarError(tarea.getException());
        });
        Thread hilo = new Thread(tarea, "consultar-respaldo");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void mostrar(List<MovimientoNube> filas, LocalDate desde, LocalDate hasta) {
        tblRespaldo.setItems(FXCollections.observableArrayList(filas));

        BigDecimal gastos = BigDecimal.ZERO;
        BigDecimal ingresos = BigDecimal.ZERO;
        for (MovimientoNube m : filas) {
            if ("GASTO".equals(m.tipo())) {
                gastos = gastos.add(m.monto());
            } else {
                ingresos = ingresos.add(m.monto());
            }
        }
        lblResumen.setText(filas.size() + " movimientos del " + desde.format(FORMATO_FECHA)
                + " al " + hasta.format(FORMATO_FECHA)
                + "   ·   Gastos: C$ " + gastos.setScale(2, RoundingMode.HALF_UP).toPlainString()
                + "   ·   Ingresos: C$ " + ingresos.setScale(2, RoundingMode.HALF_UP).toPlainString());
    }

    private static <T> TableCell<MovimientoNube, T> celdaConFormato(Function<T, String> formato) {
        return new TableCell<>() {
            @Override
            protected void updateItem(T valor, boolean vacia) {
                super.updateItem(valor, vacia);
                setText(vacia || valor == null ? null : formato.apply(valor));
            }
        };
    }
}
