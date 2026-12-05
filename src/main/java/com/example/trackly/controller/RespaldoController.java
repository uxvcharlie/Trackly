package com.example.trackly.controller;

import com.example.trackly.Moneda;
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
    @FXML private Label lblPagina;
    @FXML private Label lblDetalle;
    @FXML private Button btnAnterior;
    @FXML private Button btnSiguiente;

    private static final int POR_PAGINA = 200;
    private int pagina = 0;
    private LocalDate desdeConsultado;
    private LocalDate hastaConsultado;
    private RespaldoNube.PaginaNube ultimoResultado;
    private int ultimoOffset;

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
        colNota.setCellFactory(Celdas.conTooltip());
        colCategoria.setCellFactory(Celdas.conTooltip());
        btnAnterior.setDisable(true);
        btnSiguiente.setDisable(true);
        colMonto.setText("Monto (" + Moneda.simbolo() + ")");
        colMonto.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().monto()));
        colMonto.setCellFactory(columna -> celdaConFormato(Moneda::formatearNumero));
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

    /** Botón Consultar: valida el rango y trae la primera página. */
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
        desdeConsultado = desde;
        hastaConsultado = hasta;
        pagina = 0;
        cargarPagina();
    }

    @FXML
    private void paginaAnterior() {
        pagina--;
        cargarPagina();
    }

    @FXML
    private void paginaSiguiente() {
        pagina++;
        cargarPagina();
    }

    /** GET de una sola página; la red va en otro hilo para que la ventana no se congele. */
    private void cargarPagina() {
        LocalDate desde = desdeConsultado;
        LocalDate hasta = hastaConsultado;
        int offset = pagina * POR_PAGINA;
        Task<RespaldoNube.PaginaNube> tarea = new Task<>() {
            @Override
            protected RespaldoNube.PaginaNube call() {
                return new RespaldoNube(SupabaseCliente.desdeEntorno())
                        .traerPagina(usuario, desde, hasta, offset, POR_PAGINA);
            }
        };
        bloquear(true);
        lblResumen.setText("Consultando Supabase...");
        lblDetalle.setText("");
        tarea.setOnSucceeded(e -> mostrar(tarea.getValue(), desde, hasta, offset));
        tarea.setOnFailed(e -> {
            bloquear(false);
            lblResumen.setText("");
            AvisosNube.mostrarError(tarea.getException());
        });
        Thread hilo = new Thread(tarea, "consultar-respaldo");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void bloquear(boolean si) {
        btnConsultar.setDisable(si);
        btnAnterior.setDisable(si);
        btnSiguiente.setDisable(si);
    }

    /** Actualiza los montos y el encabezado si el usuario cambia de moneda con esta ventana abierta. */
    public void refrescarMoneda() {
        colMonto.setText("Monto (" + Moneda.simbolo() + ")");
        tblRespaldo.refresh();
        if (ultimoResultado != null && desdeConsultado != null && hastaConsultado != null) {
            actualizarDetalle(ultimoResultado.filas(), ultimoOffset);
        }
    }

    private void mostrar(RespaldoNube.PaginaNube respuesta, LocalDate desde, LocalDate hasta, int offset) {
        ultimoResultado = respuesta;
        ultimoOffset = offset;
        List<MovimientoNube> filas = respuesta.filas();
        tblRespaldo.setItems(FXCollections.observableArrayList(filas));
        tblRespaldo.scrollTo(0);

        long total = respuesta.total() < 0 ? filas.size() : respuesta.total();
        int paginas = (int) Math.max(1, (total + POR_PAGINA - 1) / POR_PAGINA);
        lblResumen.setText(String.format("%,d", total) + (total == 1 ? " movimiento" : " movimientos")
                + " en Supabase entre el " + desde.format(FORMATO_FECHA) + " y el " + hasta.format(FORMATO_FECHA) + ".");
        actualizarDetalle(filas, offset);
        lblPagina.setText("Página " + (pagina + 1) + " de " + paginas);
        btnConsultar.setDisable(false);
        btnAnterior.setDisable(pagina == 0);
        btnSiguiente.setDisable(pagina >= paginas - 1);
    }

    private void actualizarDetalle(List<MovimientoNube> filas, int offset) {
        if (filas.isEmpty()) {
            lblDetalle.setText("");
            return;
        }
        BigDecimal gastos = BigDecimal.ZERO;
        BigDecimal ingresos = BigDecimal.ZERO;
        for (MovimientoNube m : filas) {
            if ("GASTO".equals(m.tipo())) {
                gastos = gastos.add(m.monto());
            } else {
                ingresos = ingresos.add(m.monto());
            }
        }
        lblDetalle.setText("Filas " + (offset + 1) + " a " + (offset + filas.size()) + ". En esta página hay "
                + Moneda.formatear(gastos) + " en gastos y " + Moneda.formatear(ingresos) + " en ingresos.");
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
