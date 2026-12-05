package com.example.trackly.controller;

import com.example.trackly.Moneda;
import com.example.trackly.Tema;
import com.example.trackly.dao.MovimientoDAO;
import com.example.trackly.dao.RecordatorioDAO;
import com.example.trackly.database.Sesion;
import com.example.trackly.model.Categoria;
import com.example.trackly.model.Recordatorio;
import com.example.trackly.servicio.ResumenMes;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class RecordatoriosController {

    @FXML
    private CheckBox chkMostrarHechos;

    @FXML
    private TableView<Recordatorio> tblRecordatorios;
    @FXML
    private TableColumn<Recordatorio, String> colFecha;
    @FXML
    private TableColumn<Recordatorio, String> colHora;
    @FXML
    private TableColumn<Recordatorio, String> colTitulo;
    @FXML
    private TableColumn<Recordatorio, String> colMonto;
    @FXML
    private TableColumn<Recordatorio, String> colCategoria;
    @FXML
    private TableColumn<Recordatorio, String> colEstado;

    @FXML
    private TextField txtTitulo;
    @FXML
    private DatePicker dpFecha;
    @FXML
    private HoraController horaController;   // fx:id="hora" + "Controller"
    @FXML
    private CheckBox chkPago;
    @FXML
    private Label lblMonto;
    @FXML
    private TextField txtMonto;
    @FXML
    private ComboBox<Categoria> cmbCategoria;
    @FXML
    private CheckBox chkMensual;
    @FXML
    private Button btnHecho;
    @FXML
    private Button btnPagar;
    @FXML
    private Button btnBorrar;
    @FXML
    private Label lblMensaje;

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");

    private Recordatorio seleccionado;
    private String montoOriginalMostrado;
    private BigDecimal tasaDelCampo = Moneda.tasaActual();   // tasa con la que está escrito txtMonto

    @FXML
    private void initialize() {
        configurarTabla();
        cargarCategorias();
        configurarFormulario();
        actualizarEtiquetasMoneda();
        cargarRecordatorios();
        nuevo();
    }


    private void configurarTabla() {
        colFecha.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getFechaHora().toLocalDate().format(FORMATO_FECHA)));
        colHora.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getFechaHora().toLocalTime().format(FORMATO_HORA)));
        colTitulo.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getTitulo()));
        colMonto.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().esPago() ? Moneda.formatearNumero(c.getValue().getMonto()) : "—"));
        colCategoria.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getCategoria() == null ? "—"
                        : c.getValue().getCategoria().getNombre()));
        colEstado.setCellValueFactory(c ->
                new SimpleStringProperty(estado(c.getValue())));

        colTitulo.setCellFactory(Celdas.conTooltip());
        colCategoria.setCellFactory(Celdas.conTooltip());

        tblRecordatorios.getSelectionModel().selectedItemProperty().addListener((obs, viejo, nuevo) -> {
            if (nuevo != null) {
                cargarEnFormulario(nuevo);
                lblMensaje.setText("");
            }
        });
        btnBorrar.disableProperty().bind(tblRecordatorios.getSelectionModel().selectedItemProperty().isNull());
    }

    private void cargarCategorias() {
        cmbCategoria.setItems(FXCollections.observableArrayList(MovimientoDAO.listarCategorias()));
    }

    private void configurarFormulario() {
        dpFecha.setConverter(new javafx.util.converter.LocalDateStringConverter(FORMATO_FECHA, FORMATO_FECHA));
        dpFecha.setPromptText("dd/mm/aaaa");
        chkPago.selectedProperty().addListener((obs, viejo, nuevo) -> activarCamposPago(nuevo));
    }

    private void activarCamposPago(boolean esPago) {
        txtMonto.setDisable(!esPago);
        cmbCategoria.setDisable(!esPago);
        chkMensual.setDisable(!esPago);
        if (!esPago) {
            txtMonto.clear();
            cmbCategoria.setValue(null);
            chkMensual.setSelected(false);
        }
    }


    /** Se llama al abrir la pestaña. */
    public void recargar() {
        actualizarEtiquetasMoneda();
        cargarRecordatorios();
    }

    /** Se llama al cambiar la moneda o las tasas de cambio desde la barra superior. */
    public void refrescarMoneda() {
        actualizarEtiquetasMoneda();
        String texto = txtMonto.getText() == null ? "" : txtMonto.getText().trim();
        boolean sinEditar = seleccionado != null && seleccionado.esPago() && texto.equals(montoOriginalMostrado);
        if (seleccionado != null && seleccionado.esPago()) {
            montoOriginalMostrado = Moneda.paraCampo(seleccionado.getMonto());
        }
        // Si no lo tocó, se muestra lo guardado; si escribió algo, se convierte para no cambiar la cantidad.
        txtMonto.setText(sinEditar ? montoOriginalMostrado : Moneda.convertirCampo(txtMonto.getText(), tasaDelCampo));
        tasaDelCampo = Moneda.tasaActual();
        cargarRecordatorios();
    }

    private void actualizarEtiquetasMoneda() {
        String etiqueta = "Monto (" + Moneda.simbolo() + ")";
        colMonto.setText(etiqueta);
        lblMonto.setText(etiqueta);
    }

    private void cargarRecordatorios() {
        tblRecordatorios.setItems(FXCollections.observableArrayList(
                RecordatorioDAO.listar(idUsuario(), chkMostrarHechos.isSelected())));
    }

    private void cargarEnFormulario(Recordatorio r) {
        seleccionado = r;
        txtTitulo.setText(r.getTitulo());
        dpFecha.setValue(r.getFechaHora().toLocalDate());
        horaController.setHora(r.getFechaHora().toLocalTime());
        chkPago.setSelected(r.esPago());
        activarCamposPago(r.esPago());
        if (r.esPago()) {
            montoOriginalMostrado = Moneda.paraCampo(r.getMonto());
            txtMonto.setText(montoOriginalMostrado);
            cmbCategoria.setValue(buscarCategoria(r.getCategoria().getId()));
            chkMensual.setSelected(r.isMensual());
        } else {
            montoOriginalMostrado = null;
        }
        actualizarBotones();
    }

    private void actualizarBotones() {
        boolean pendiente = seleccionado != null && !seleccionado.isHecho();
        btnPagar.setDisable(!(pendiente && seleccionado.esPago()));
        btnHecho.setDisable(!(pendiente && !seleccionado.esPago()));
    }

    private String estado(Recordatorio r) {
        if (r.isHecho()) {
            return r.esPago() ? "Pagado" : "Hecho";
        }
        return r.getFechaHora().isBefore(LocalDateTime.now()) ? "Vencido" : "Pendiente";
    }


    @FXML
    private void filtrar() {
        cargarRecordatorios();
    }

    @FXML
    private void nuevo() {
        seleccionado = null;
        montoOriginalMostrado = null;
        tblRecordatorios.getSelectionModel().clearSelection();
        txtTitulo.clear();
        dpFecha.setValue(LocalDate.now());
        horaController.limpiar();
        chkPago.setSelected(false);
        activarCamposPago(false);
        actualizarBotones();
    }

    @FXML
    private void guardar() {
        String titulo = txtTitulo.getText().trim();
        LocalDate fecha = dpFecha.getValue();

        if (titulo.isEmpty()) {
            mostrarAviso("Escribí un título.");
            return;
        }
        if (titulo.length() > 100) {
            mostrarAviso("El título no puede pasar de 100 caracteres.");
            return;
        }
        if (fecha == null) {
            mostrarAviso("Elegí la fecha.");
            return;
        }
        LocalTime hora = horaController.getHora();   // valida y marca el campo si está mal
        if (hora == null) {
            horaController.enfocarError();
            return;   // el campo de hora ya muestra qué está mal
        }
        if (seleccionado != null && seleccionado.isHecho()) {
            mostrarAviso("Ese recordatorio ya está hecho y no se puede editar.");
            return;
        }

        BigDecimal monto = null;
        Categoria categoria = null;
        boolean mensual = false;
        if (chkPago.isSelected()) {
            monto = leerMonto();
            categoria = cmbCategoria.getValue();
            mensual = chkMensual.isSelected();
            if (monto == null) {
                mostrarAviso("El monto tiene que ser un número mayor que 0.");
                return;
            }
            if (categoria == null) {
                mostrarAviso("Elegí la categoría del pago.");
                return;
            }
        }

        LocalDateTime fechaHora = LocalDateTime.of(fecha, hora);
        if (monto != null) {
            String sinSaldo = revisarSaldo(monto, fechaHora);
            if (sinSaldo != null) {
                mostrarAviso(sinSaldo);
                return;
            }
        }
        try {
            if (seleccionado == null) {
                RecordatorioDAO.guardar(new Recordatorio(Sesion.getUsuario(), titulo, fechaHora,
                        monto, categoria, mensual));
            } else {
                RecordatorioDAO.actualizar(seleccionado.getId(), idUsuario(), titulo, fechaHora,
                        monto, categoria, mensual);
            }
            boolean eraNuevo = seleccionado == null;
            cargarRecordatorios();
            nuevo();
            exito(eraNuevo ? "Recordatorio guardado." : "Cambios guardados.");
        } catch (RuntimeException e) {
            mostrarAviso("No se pudo guardar el recordatorio.");
            e.printStackTrace();
        }
    }

    @FXML
    private void borrar() {
        if (seleccionado == null) {
            mostrarAviso("Seleccioná un recordatorio de la tabla.");
            return;
        }
        if (!confirmar("¿Borrar este recordatorio?")) {
            return;
        }
        try {
            RecordatorioDAO.borrar(seleccionado.getId(), idUsuario());
            cargarRecordatorios();
            nuevo();
            exito("Recordatorio borrado.");
        } catch (RuntimeException e) {
            mostrarAviso("No se pudo borrar el recordatorio.");
            e.printStackTrace();
        }
    }

    @FXML
    private void marcarHecho() {
        if (seleccionado == null || seleccionado.esPago()) {
            mostrarAviso("Seleccioná un recordatorio que no sea pago.");
            return;
        }
        try {
            RecordatorioDAO.marcarHecho(seleccionado.getId(), idUsuario());
            cargarRecordatorios();
            nuevo();
            exito("Marcado como hecho.");
        } catch (RuntimeException e) {
            mostrarAviso("No se pudo marcar como hecho.");
            e.printStackTrace();
        }
    }

    @FXML
    private void pagar() {
        if (seleccionado == null || !seleccionado.esPago() || seleccionado.isHecho()) {
            mostrarAviso("Seleccioná un pago pendiente.");
            return;
        }
        // Un pago de un mes que todavía no llega no está en los pendientes de este mes:
        // al pagarlo antes, el gasto cae hoy y le resta a este mes
        if (YearMonth.from(seleccionado.getFechaHora()).isAfter(YearMonth.now())) {
            String sinSaldo = avisoSinSaldo(YearMonth.now(), seleccionado.getMonto().negate());
            if (sinSaldo != null) {
                mostrarAviso(sinSaldo);
                return;
            }
        }
        String mensaje = "Se va a registrar un gasto de " + Moneda.formatear(seleccionado.getMonto())
                + " en Finanzas.";
        if (seleccionado.isMensual()) {
            mensaje += " También se crea el recordatorio del próximo mes.";
        }
        if (!confirmar(mensaje)) {
            return;
        }
        try {
            RecordatorioDAO.pagar(seleccionado.getId(), idUsuario());
            cargarRecordatorios();
            nuevo();
            Alert listo = new Alert(Alert.AlertType.INFORMATION, "Pago registrado. Ya aparece en Finanzas.");
            listo.setHeaderText(null);
            Tema.aplicar(listo);
            listo.showAndWait();
        } catch (RuntimeException e) {
            mostrarAviso("No se pudo registrar el pago. No se guardó nada.");
            e.printStackTrace();
        }
    }


    /**
     * Un pago pendiente le resta al disponible desde su mes (igual que en Inicio).
     * Si se está editando un pago de ese mes o de antes, su monto viejo se devuelve primero.
     */
    private String revisarSaldo(BigDecimal monto, LocalDateTime fechaHora) {
        YearMonth mes = YearMonth.from(fechaHora);
        BigDecimal cambio = monto.negate();
        if (seleccionado != null && seleccionado.esPago() && !seleccionado.isHecho()
                && !YearMonth.from(seleccionado.getFechaHora()).isAfter(mes)) {
            cambio = cambio.add(seleccionado.getMonto());
        }
        return avisoSinSaldo(mes, cambio);
    }

    /** Devuelve el aviso si el cambio deja el mes en negativo, o null si alcanza. */
    private String avisoSinSaldo(YearMonth mes, BigDecimal cambio) {
        if (cambio.signum() >= 0) {
            return null;
        }
        BigDecimal disponible = ResumenMes.disponibleDelMes(idUsuario(),
                Sesion.getUsuario().getPresupuestoMes(), mes);
        BigDecimal despues = disponible.add(cambio);
        if (despues.signum() >= 0) {
            return null;
        }
        String nombreMes = mes.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("es")));
        return "No te alcanza: en " + nombreMes + " te quedan " + Moneda.formatear(disponible.max(BigDecimal.ZERO))
                + " y con este pago quedarías en " + Moneda.formatear(despues) + ". Bajá el monto o subí el presupuesto.";
    }

    private Integer idUsuario() {
        return Sesion.getUsuario().getId();
    }

    private BigDecimal leerMonto() {
        String texto = txtMonto.getText().trim();
        if (seleccionado != null && seleccionado.esPago() && montoOriginalMostrado != null
                && texto.equals(montoOriginalMostrado)) {
            return seleccionado.getMonto();
        }
        try {
            BigDecimal visible = new BigDecimal(texto.replace(",", ""));
            if (visible.signum() <= 0) {
                return null;
            }
            BigDecimal enBase = Moneda.aBase(visible);
            return Moneda.esValidoEnBase(enBase, false) ? enBase : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Categoria buscarCategoria(Integer id) {
        for (Categoria c : cmbCategoria.getItems()) {
            if (c.getId().equals(id)) {
                return c;
            }
        }
        return null;
    }

    private boolean confirmar(String mensaje) {
        Alert alerta = new Alert(Alert.AlertType.CONFIRMATION, mensaje, ButtonType.YES, ButtonType.NO);
        alerta.setHeaderText(null);
        Tema.aplicar(alerta);
        return alerta.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    private void exito(String texto) {
        lblMensaje.getStyleClass().setAll("label", "exito");
        lblMensaje.setText(texto);
    }

    private void mostrarAviso(String mensaje) {
        Alert alerta = new Alert(Alert.AlertType.WARNING, mensaje);
        alerta.setHeaderText(null);
        Tema.aplicar(alerta);
        alerta.showAndWait();
    }
}