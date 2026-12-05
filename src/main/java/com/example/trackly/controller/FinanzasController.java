package com.example.trackly.controller;

import com.example.trackly.Moneda;
import com.example.trackly.Tema;
import com.example.trackly.TracklyApplication;
import com.example.trackly.dao.MovimientoDAO;
import com.example.trackly.database.Sesion;
import com.example.trackly.model.Categoria;
import com.example.trackly.model.Clase;
import com.example.trackly.model.Movimiento;
import com.example.trackly.model.TipoMovimiento;
import com.example.trackly.model.Usuario;
import com.example.trackly.servicio.ResumenMes;
import com.example.trackly.servicio.web.RespaldoNube;
import com.example.trackly.servicio.web.SupabaseCliente;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import javafx.util.converter.LocalDateStringConverter;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

public class FinanzasController {

    @FXML private ComboBox<YearMonth> cmbFiltroMes;
    @FXML private ComboBox<Categoria> cmbFiltroCategoria;

    @FXML
    private TableView<Movimiento> tblMovimientos;
    @FXML
    private TableColumn<Movimiento, String> colFecha;
    @FXML
    private TableColumn<Movimiento, String> colTipo;
    @FXML
    private TableColumn<Movimiento, String> colCategoria;
    @FXML
    private TableColumn<Movimiento, String> colClase;
    @FXML
    private TableColumn<Movimiento, String> colNota;
    @FXML
    private TableColumn<Movimiento, String> colMonto;

    @FXML
    private ComboBox<TipoMovimiento> cmbTipo;
    @FXML
    private Label lblMonto;
    @FXML
    private TextField txtMonto;
    @FXML
    private ComboBox<Categoria> cmbCategoria;
    @FXML
    private DatePicker dpFecha;
    @FXML
    private ComboBox<Clase> cmbClase;
    @FXML
    private Label lblClaseSugerida;
    @FXML
    private TextField txtNota;

    @FXML private Button btnRespaldar;
    @FXML private Button btnVerRespaldo;
    @FXML private ComboBox<String> cmbFiltroTipo;
    @FXML private TextField txtMontoMin;
    @FXML private TextField txtMontoMax;
    @FXML private Label lblTotales;      // aquí solo salen los avisos del filtro
    @FXML private Label lblCantidad;
    @FXML private Label lblIngresos;
    @FXML private Label lblGastos;
    @FXML private Label lblBalance;
    @FXML private Label lblMensaje;
    @FXML private Button btnBorrar;
    @FXML private Button btnAnterior;
    @FXML private Button btnSiguiente;
    @FXML private Label lblPagina;

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FORMATO_MES =
            DateTimeFormatter.ofPattern("MMMM yyyy", Locale.of("es", "NI"));

    private static final int POR_PAGINA = 100;   // con miles de movimientos la tabla carga de 100 en 100
    private static final String TODOS = "Todos", GASTOS = "Gastos", INGRESOS = "Ingresos";

    private Movimiento seleccionado;
    private String montoOriginalMostrado;
    private BigDecimal tasaDelCampo = Moneda.tasaActual();   // tasa con la que está escrito txtMonto
    private int pagina = 0;

    @FXML
    private void initialize() {
        configurarTabla();
        cargarCombos();
        configurarFormulario();
        actualizarEtiquetasMoneda();
        cargarMovimientos();
        nuevo();
    }

    private void configurarTabla() {
        colFecha.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getFecha().format(FORMATO_FECHA)));
        colTipo.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getTipo() == TipoMovimiento.GASTO ? "Gasto" : "Ingreso"));
        colCategoria.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getCategoria().getNombre()));
        colClase.setCellValueFactory(c -> {
            Clase clase = c.getValue().getClase();
            return new SimpleStringProperty(clase == null ? "—" : clase.getMateria());
        });
        colNota.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getNota() == null ? "" : c.getValue().getNota()));
        colMonto.setCellValueFactory(c -> {
            Movimiento m = c.getValue();
            String signo = m.getTipo() == TipoMovimiento.GASTO ? "-" : "+";
            return new SimpleStringProperty(signo + Moneda.formatearNumero(m.getMonto()));
        });

        // textos largos: "…" en la celda y completo en el tooltip
        colNota.setCellFactory(Celdas.conTooltip());
        colCategoria.setCellFactory(Celdas.conTooltip());
        colClase.setCellFactory(Celdas.conTooltip());

        tblMovimientos.getSelectionModel().selectedItemProperty().addListener((obs, viejo, nuevo) -> {
            if (nuevo != null) {
                cargarEnFormulario(nuevo);
                lblMensaje.setText("");
            }
        });
        // Borrar solo se puede con una fila elegida
        btnBorrar.disableProperty().bind(tblMovimientos.getSelectionModel().selectedItemProperty().isNull());
    }

    /** Se llama al abrir la pestaña: trae las clases nuevas del Horario y los gastos que creó Pagar. */
    public void recargar() {
        Clase claseElegida = cmbClase.getValue();
        cmbClase.setItems(FXCollections.observableArrayList(MovimientoDAO.listarClases(idUsuario())));
        if (claseElegida != null) {
            cmbClase.setValue(buscarPorId(cmbClase.getItems(), Clase::getId, claseElegida.getId()));
        }
        actualizarEtiquetasMoneda();
        cargarMovimientos();
    }

    /** Se llama al cambiar la moneda o las tasas de cambio desde la barra superior. */
    public void refrescarMoneda() {
        actualizarEtiquetasMoneda();
        String texto = txtMonto.getText() == null ? "" : txtMonto.getText().trim();
        boolean sinEditar = seleccionado != null && texto.equals(montoOriginalMostrado);
        if (seleccionado != null) {
            montoOriginalMostrado = Moneda.paraCampo(seleccionado.getMonto());
        }
        // Si no lo tocó, se muestra lo guardado; si escribió algo, se convierte para no cambiar la cantidad.
        txtMonto.setText(sinEditar ? montoOriginalMostrado : Moneda.convertirCampo(txtMonto.getText(), tasaDelCampo));
        tasaDelCampo = Moneda.tasaActual();
        cargarMovimientos();
    }

    private void actualizarEtiquetasMoneda() {
        String etiqueta = "Monto (" + Moneda.simbolo() + ")";
        colMonto.setText(etiqueta);
        lblMonto.setText(etiqueta);
    }

    private void cargarCombos() {
        List<Categoria> categorias = MovimientoDAO.listarCategorias();
        cmbCategoria.setItems(FXCollections.observableArrayList(categorias));
        cmbFiltroCategoria.setItems(FXCollections.observableArrayList(categorias));
        cmbClase.setItems(FXCollections.observableArrayList(MovimientoDAO.listarClases(idUsuario())));
        cmbTipo.setItems(FXCollections.observableArrayList(TipoMovimiento.values()));
        cmbTipo.setConverter(new StringConverter<>() {
            @Override
            public String toString(TipoMovimiento tipo) {
                return tipo == null ? "" : tipo == TipoMovimiento.GASTO ? "Gasto" : "Ingreso";
            }

            @Override
            public TipoMovimiento fromString(String texto) {
                return null;
            }
        });
        // la fecha se escribe y se ve como 30/11/2026, sin importar el idioma de la PC
        dpFecha.setConverter(new LocalDateStringConverter(FORMATO_FECHA, FORMATO_FECHA));
        dpFecha.setPromptText("dd/mm/aaaa");

        ObservableList<YearMonth> meses = FXCollections.observableArrayList();
        YearMonth actual = YearMonth.now();
        for (int i = 0; i < 12; i++) {
            meses.add(actual.minusMonths(i));
        }
        cmbFiltroMes.setItems(meses);
        cmbFiltroTipo.setItems(FXCollections.observableArrayList(TODOS, GASTOS, INGRESOS));
        cmbFiltroTipo.setValue(TODOS);
        cmbFiltroMes.setConverter(new StringConverter<>() {
            @Override
            public String toString(YearMonth mes) {
                return mes == null ? "" : mes.format(FORMATO_MES);
            }

            @Override
            public YearMonth fromString(String texto) {
                return null;
            }
        });
        // por defecto solo el mes actual: no se carga todo el historial de una vez
        cmbFiltroMes.setValue(actual);
    }

    private void configurarFormulario() {
        cmbTipo.valueProperty().addListener((obs, viejo, nuevo) -> {
            boolean esGasto = nuevo == TipoMovimiento.GASTO;
            cmbClase.setDisable(!esGasto);
            if (!esGasto) {
                cmbClase.setValue(null);
            }
            sugerirClase();
        });
        dpFecha.valueProperty().addListener((obs, viejo, nuevo) -> sugerirClase());
    }

    /** Arma el filtro con lo que hay arriba. Devuelve null (y avisa) si un monto está mal escrito. */
    private MovimientoDAO.Filtro filtroActual() {
        YearMonth mes = cmbFiltroMes.getValue();
        Categoria categoria = cmbFiltroCategoria.getValue();
        TipoMovimiento tipo = GASTOS.equals(cmbFiltroTipo.getValue()) ? TipoMovimiento.GASTO
                : INGRESOS.equals(cmbFiltroTipo.getValue()) ? TipoMovimiento.INGRESO : null;
        BigDecimal min, max;
        try {
            min = montoDeFiltro(txtMontoMin);
            max = montoDeFiltro(txtMontoMax);
        } catch (NumberFormatException e) {
            lblTotales.setText("El monto del filtro tiene que ser un número, por ejemplo 100 o 250.50.");
            return null;
        }
        if (min != null && max != null && min.compareTo(max) > 0) {
            lblTotales.setText("El monto \"desde\" no puede ser mayor que el \"hasta\".");
            return null;
        }
        return new MovimientoDAO.Filtro(mes == null ? null : mes.atDay(1), mes == null ? null : mes.atEndOfMonth(),
                categoria == null ? null : categoria.getId(), tipo,
                min == null ? null : Moneda.aBase(min),
                max == null ? null : Moneda.aBase(max));
    }

    private static BigDecimal montoDeFiltro(TextField campo) {
        String texto = campo.getText().trim().replace(",", "");
        return texto.isEmpty() ? null : new BigDecimal(texto);
    }

    private void cargarMovimientos() {
        MovimientoDAO.Filtro filtro = filtroActual();
        if (filtro == null) {
            return;
        }
        // los totales los suma la base con todo lo filtrado; la tabla solo trae la página
        MovimientoDAO.Resumen r = MovimientoDAO.resumen(idUsuario(), filtro);
        int paginas = (int) Math.max(1, (r.cantidad() + POR_PAGINA - 1) / POR_PAGINA);
        pagina = Math.min(pagina, paginas - 1);
        tblMovimientos.setItems(FXCollections.observableArrayList(
                MovimientoDAO.listar(idUsuario(), filtro, pagina * POR_PAGINA, POR_PAGINA)));

        lblTotales.setText("");
        lblCantidad.setText(String.format("%,d", r.cantidad()));
        lblIngresos.setText(Moneda.formatear(r.ingresos()));
        lblGastos.setText(Moneda.formatear(r.gastos()));
        lblBalance.setText(Moneda.formatear(r.balance()));
        lblBalance.getStyleClass().remove("negativo");
        if (r.balance().signum() < 0) {
            lblBalance.getStyleClass().add("negativo");
        }
        lblPagina.setText("Página " + (pagina + 1) + " de " + paginas);
        btnAnterior.setDisable(pagina == 0);
        btnSiguiente.setDisable(pagina >= paginas - 1);
    }

    @FXML
    private void paginaAnterior() {
        pagina--;
        cargarMovimientos();
    }

    @FXML
    private void paginaSiguiente() {
        pagina++;
        cargarMovimientos();
    }

    private void cargarEnFormulario(Movimiento m) {
        seleccionado = m;
        cmbTipo.setValue(m.getTipo());
        montoOriginalMostrado = Moneda.paraCampo(m.getMonto());
        txtMonto.setText(montoOriginalMostrado);
        cmbCategoria.setValue(buscarPorId(cmbCategoria.getItems(), Categoria::getId, m.getCategoria().getId()));
        dpFecha.setValue(m.getFecha());
        cmbClase.setValue(m.getClase() == null ? null
                : buscarPorId(cmbClase.getItems(), Clase::getId, m.getClase().getId()));
        txtNota.setText(m.getNota() == null ? "" : m.getNota());
        lblClaseSugerida.setText("");
    }

    private void sugerirClase() {
        lblClaseSugerida.setText("");
        if (seleccionado != null || cmbTipo.getValue() != TipoMovimiento.GASTO) {
            return;
        }
        if (!LocalDate.now().equals(dpFecha.getValue())) {
            return;
        }
        int hoy = LocalDate.now().getDayOfWeek().getValue();
        LocalTime ahora = LocalTime.now();
        for (Clase clase : cmbClase.getItems()) {
            if (clase.getDia() == hoy
                    && !ahora.isBefore(clase.getHoraInicio())
                    && ahora.isBefore(clase.getHoraFin())) {
                cmbClase.setValue(clase);
                lblClaseSugerida.setText("Sugerida: " + clase.getMateria()
                        + " (" + clase.getHoraInicio() + " - " + clase.getHoraFin() + ")");
                return;
            }
        }
    }

    @FXML
    private void filtrar() {
        pagina = 0;
        cargarMovimientos();
    }

    @FXML
    private void quitarFiltros() {
        cmbFiltroMes.setValue(null);
        cmbFiltroCategoria.setValue(null);
        cmbFiltroTipo.setValue(TODOS);
        txtMontoMin.clear();
        txtMontoMax.clear();
        pagina = 0;
        cargarMovimientos();
    }

    @FXML
    private void nuevo() {
        seleccionado = null;
        montoOriginalMostrado = null;
        tblMovimientos.getSelectionModel().clearSelection();
        cmbTipo.setValue(TipoMovimiento.GASTO);
        txtMonto.clear();
        cmbCategoria.setValue(null);
        cmbClase.setValue(null);
        dpFecha.setValue(LocalDate.now());
        txtNota.clear();
        sugerirClase();
    }

    @FXML
    private void guardar() {
        TipoMovimiento tipo = cmbTipo.getValue();
        Categoria categoria = cmbCategoria.getValue();
        LocalDate fecha = dpFecha.getValue();
        BigDecimal monto = leerMonto();
        String nota = txtNota.getText().trim();

        if (tipo == null || categoria == null || fecha == null) {
            mostrarAviso("Completá el tipo, la categoría y la fecha.");
            return;
        }
        if (monto == null) {
            mostrarAviso("El monto tiene que ser un número mayor que 0.");
            return;
        }
        if (nota.length() > 150) {
            mostrarAviso("La nota no puede pasar de 150 caracteres.");
            return;
        }

        String sinSaldo = revisarSaldo(seleccionado, tipo, monto, fecha);
        if (sinSaldo != null) {
            mostrarAviso(sinSaldo);
            return;
        }

        Clase clase = tipo == TipoMovimiento.GASTO ? cmbClase.getValue() : null;
        String notaFinal = nota.isEmpty() ? null : nota;

        try {
            if (seleccionado == null) {
                MovimientoDAO.guardar(new Movimiento(Sesion.getUsuario(), categoria, clase,
                        tipo, monto, fecha, notaFinal));
            } else {
                MovimientoDAO.actualizar(seleccionado.getId(), idUsuario(), categoria, clase,
                        tipo, monto, fecha, notaFinal);
            }
            boolean eraNuevo = seleccionado == null;
            cargarMovimientos();
            nuevo();
            exito(eraNuevo ? "Movimiento guardado." : "Cambios guardados.");
        } catch (RuntimeException e) {
            mostrarAviso("No se pudo guardar el movimiento.");
            e.printStackTrace();
        }
    }

    @FXML
    private void borrar() {
        if (seleccionado == null) {
            mostrarAviso("Seleccioná un movimiento de la tabla.");
            return;
        }
        // borrar un ingreso también puede dejar el mes en negativo
        String sinSaldo = revisarSaldo(seleccionado, null, null, null);
        if (sinSaldo != null) {
            mostrarAviso(sinSaldo);
            return;
        }
        Alert confirmar = new Alert(Alert.AlertType.CONFIRMATION,
                "¿Borrar este movimiento?", ButtonType.YES, ButtonType.NO);
        confirmar.setHeaderText(null);
        Tema.aplicar(confirmar);
        if (confirmar.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) {
            return;
        }
        try {
            MovimientoDAO.borrar(seleccionado.getId(), idUsuario());
            cargarMovimientos();
            nuevo();
            exito("Movimiento borrado.");
        } catch (RuntimeException e) {
            mostrarAviso("No se pudo borrar el movimiento.");
            e.printStackTrace();
        }
    }

    // ---------- Respaldo en la nube (servicio web de Supabase) ----------

    // el mes que está filtrado, o el actual si no hay filtro
    private YearMonth mesParaRespaldo() {
        return cmbFiltroMes.getValue() == null ? YearMonth.now() : cmbFiltroMes.getValue();
    }

    /** Pide el rango de fechas y sube a Supabase (POST) los movimientos de ese rango. */
    @FXML
    private void respaldarEnNube() {
        Usuario usuario = Sesion.getUsuario();
        YearMonth mes = mesParaRespaldo();
        DialogoRango.Rango rango = DialogoRango.pedir(btnRespaldar.getScene().getWindow(), "Respaldar en la nube",
                "¿Qué movimientos querés subir a Supabase?", "Respaldar",
                mes.atDay(1), mes.atEndOfMonth()).orElse(null);
        if (rango == null) {
            return;   // le dio Cancelar
        }
        Task<Integer> tarea = new Task<>() {
            @Override
            protected Integer call() {
                // la red y la base van aquí, fuera del hilo de la pantalla
                return new RespaldoNube(SupabaseCliente.desdeEntorno())
                        .respaldarRango(usuario, rango.desde(), rango.hasta());
            }
        };
        String periodo = "del " + rango.desde().format(FORMATO_FECHA) + " al " + rango.hasta().format(FORMATO_FECHA);
        tarea.setOnSucceeded(e -> {
            bloquearBotonesNube(false);
            int subidos = tarea.getValue();
            String texto = subidos == 0
                    ? "No hay movimientos " + periodo + " para respaldar."
                    : "Se respaldaron " + subidos + " movimientos " + periodo + " en Supabase.";
            mostrarInfo("Respaldo en la nube", texto);
        });
        tarea.setOnFailed(e -> {
            bloquearBotonesNube(false);
            AvisosNube.mostrarError(tarea.getException());
        });
        bloquearBotonesNube(true);
        Thread hilo = new Thread(tarea, "respaldo-nube");
        hilo.setDaemon(true);
        hilo.start();
    }

    /** Abre la ventana "Consultar respaldo" (respaldo.fxml) con el mes filtrado como rango inicial. */
    @FXML
    private void verRespaldo() {
        YearMonth mes = mesParaRespaldo();
        try {
            FXMLLoader loader = new FXMLLoader(TracklyApplication.class.getResource("respaldo.fxml"));
            Scene escena = new Scene(loader.load());
            Tema.aplicar(escena);
            Stage ventana = new Stage();
            ventana.initOwner(btnVerRespaldo.getScene().getWindow());
            ventana.setTitle("Trackly - Consultar respaldo");
            ventana.setScene(escena);
            RespaldoController controlador = loader.getController();
            Runnable alCambiarMoneda = controlador::refrescarMoneda;
            Moneda.agregarListener(alCambiarMoneda);
            ventana.setOnHidden(ev -> Moneda.quitarListener(alCambiarMoneda));
            ventana.show();
            controlador.iniciar(Sesion.getUsuario(), mes.atDay(1), mes.atEndOfMonth());
        } catch (IOException e) {
            e.printStackTrace();
            mostrarAviso("No se pudo abrir la ventana del respaldo.");
        }
    }

    private void bloquearBotonesNube(boolean bloquear) {
        btnRespaldar.setDisable(bloquear);
        btnVerRespaldo.setDisable(bloquear);
    }

    private void mostrarInfo(String titulo, String mensaje) {
        Alert alerta = new Alert(Alert.AlertType.INFORMATION, mensaje);
        alerta.setTitle(titulo);
        alerta.setHeaderText(null);
        Tema.aplicar(alerta);
        alerta.showAndWait();
    }

    private Integer idUsuario() {
        return Sesion.getUsuario().getId();
    }

    private BigDecimal leerMonto() {
        String texto = txtMonto.getText().trim();
        if (seleccionado != null && montoOriginalMostrado != null && texto.equals(montoOriginalMostrado)) {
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

    private <T> T buscarPorId(List<T> lista, Function<T, Integer> getId, Integer id) {
        for (T item : lista) {
            if (id.equals(getId.apply(item))) {
                return item;
            }
        }
        return null;
    }

    /**
     * Revisa que el cambio no deje ningún mes con el disponible en negativo.
     * viejo = el movimiento que se edita o se borra (null si es nuevo).
     * tipoNuevo = null cuando se borra. Devuelve el aviso, o null si alcanza.
     */
    private String revisarSaldo(Movimiento viejo, TipoMovimiento tipoNuevo, BigDecimal montoNuevo,
                                LocalDate fechaNueva) {
        // cuánto cambia el disponible de cada mes: un gasto resta, un ingreso suma
        Map<YearMonth, BigDecimal> cambios = new LinkedHashMap<>();
        if (tipoNuevo != null) {
            cambios.merge(YearMonth.from(fechaNueva), efecto(tipoNuevo, montoNuevo), BigDecimal::add);
        }
        if (viejo != null) {
            cambios.merge(YearMonth.from(viejo.getFecha()),
                    efecto(viejo.getTipo(), viejo.getMonto()).negate(), BigDecimal::add);
        }
        for (Map.Entry<YearMonth, BigDecimal> cambio : cambios.entrySet()) {
            if (cambio.getValue().signum() >= 0) {
                continue;   // ese mes queda igual o con más plata
            }
            BigDecimal disponible = ResumenMes.disponibleDelMes(idUsuario(),
                    Sesion.getUsuario().getPresupuestoMes(), cambio.getKey());
            BigDecimal despues = disponible.add(cambio.getValue());
            if (despues.signum() < 0) {
                return "No te alcanza: en " + nombreMes(cambio.getKey()) + " te quedan "
                        + Moneda.formatear(disponible.max(BigDecimal.ZERO)) + " y con este cambio quedarías en "
                        + Moneda.formatear(despues) + ". Bajá el monto o subí el presupuesto.";
            }
        }
        return null;
    }

    private static BigDecimal efecto(TipoMovimiento tipo, BigDecimal monto) {
        return tipo == TipoMovimiento.INGRESO ? monto : monto.negate();
    }

    private static String conMiles(BigDecimal monto) {
        return new java.text.DecimalFormat("#,##0.00").format(monto);
    }

    private static String dinero(BigDecimal monto) {
        return monto.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String nombreMes(YearMonth mes) {
        return mes.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("es")));
    }

    /** Mensaje corto en verde debajo del formulario: confirma que se guardó. */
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