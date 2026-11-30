package com.example.trackly.controller;

import com.example.trackly.dao.MovimientoDAO;
import com.example.trackly.database.Sesion;
import com.example.trackly.model.Categoria;
import com.example.trackly.model.Clase;
import com.example.trackly.model.Movimiento;
import com.example.trackly.model.TipoMovimiento;
import com.example.trackly.model.Usuario;
import com.example.trackly.servicio.ResumenMes;
import com.example.trackly.servicio.web.MovimientoNube;
import com.example.trackly.servicio.web.RespaldoNube;
import com.example.trackly.servicio.web.SupabaseCliente;
import com.example.trackly.servicio.web.SupabaseException;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;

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

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FORMATO_MES =
            DateTimeFormatter.ofPattern("MMMM yyyy", Locale.of("es", "NI"));

    private Movimiento seleccionado;

    @FXML
    private void initialize() {
        configurarTabla();
        cargarCombos();
        configurarFormulario();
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
            return new SimpleStringProperty(signo + m.getMonto().toPlainString());
        });

        tblMovimientos.getSelectionModel().selectedItemProperty().addListener((obs, viejo, nuevo) -> {
            if (nuevo != null) {
                cargarEnFormulario(nuevo);
            }
        });
    }

    /** Se llama al abrir la pestaña: trae las clases nuevas del Horario y los gastos que creó Pagar. */
    public void recargar() {
        Clase claseElegida = cmbClase.getValue();
        cmbClase.setItems(FXCollections.observableArrayList(MovimientoDAO.listarClases(idUsuario())));
        if (claseElegida != null) {
            cmbClase.setValue(buscarPorId(cmbClase.getItems(), Clase::getId, claseElegida.getId()));
        }
        cargarMovimientos();
    }

    private void cargarCombos() {
        List<Categoria> categorias = MovimientoDAO.listarCategorias();
        cmbCategoria.setItems(FXCollections.observableArrayList(categorias));
        cmbFiltroCategoria.setItems(FXCollections.observableArrayList(categorias));
        cmbClase.setItems(FXCollections.observableArrayList(MovimientoDAO.listarClases(idUsuario())));
        cmbTipo.setItems(FXCollections.observableArrayList(TipoMovimiento.values()));

        ObservableList<YearMonth> meses = FXCollections.observableArrayList();
        YearMonth actual = YearMonth.now();
        for (int i = 0; i < 12; i++) {
            meses.add(actual.minusMonths(i));
        }
        cmbFiltroMes.setItems(meses);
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

    private void cargarMovimientos() {
        YearMonth mes = cmbFiltroMes.getValue();
        Categoria categoria = cmbFiltroCategoria.getValue();
        Integer idCategoria = categoria == null ? null : categoria.getId();
        tblMovimientos.setItems(FXCollections.observableArrayList(
                MovimientoDAO.listar(idUsuario(), mes, idCategoria)));
    }

    private void cargarEnFormulario(Movimiento m) {
        seleccionado = m;
        cmbTipo.setValue(m.getTipo());
        txtMonto.setText(m.getMonto().toPlainString());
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
        cargarMovimientos();
    }

    @FXML
    private void quitarFiltros() {
        cmbFiltroMes.setValue(null);
        cmbFiltroCategoria.setValue(null);
        cargarMovimientos();
    }

    @FXML
    private void nuevo() {
        seleccionado = null;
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
            cargarMovimientos();
            nuevo();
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
        if (confirmar.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) {
            return;
        }
        try {
            MovimientoDAO.borrar(seleccionado.getId(), idUsuario());
            cargarMovimientos();
            nuevo();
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

    @FXML
    private void respaldarEnNube() {
        Usuario usuario = Sesion.getUsuario();
        YearMonth mes = mesParaRespaldo();
        Task<Integer> tarea = new Task<>() {
            @Override
            protected Integer call() {
                // la red y la base van aquí, fuera del hilo de la pantalla
                return new RespaldoNube(SupabaseCliente.desdeEntorno()).respaldar(usuario, mes);
            }
        };
        tarea.setOnSucceeded(e -> {
            bloquearBotonesNube(false);
            int subidos = tarea.getValue();
            String texto = subidos == 0
                    ? "No hay movimientos en " + mes.format(FORMATO_MES) + " para respaldar."
                    : "Se respaldaron " + subidos + " movimientos de " + mes.format(FORMATO_MES) + " en Supabase.";
            mostrarInfo("Respaldo en la nube", texto);
        });
        tarea.setOnFailed(e -> {
            bloquearBotonesNube(false);
            mostrarErrorNube(tarea.getException());
        });
        bloquearBotonesNube(true);
        new Thread(tarea, "respaldo-nube").start();
    }

    @FXML
    private void verRespaldo() {
        Usuario usuario = Sesion.getUsuario();
        YearMonth mes = mesParaRespaldo();
        Task<List<MovimientoNube>> tarea = new Task<>() {
            @Override
            protected List<MovimientoNube> call() {
                return new RespaldoNube(SupabaseCliente.desdeEntorno()).traer(usuario, mes);
            }
        };
        tarea.setOnSucceeded(e -> {
            bloquearBotonesNube(false);
            mostrarRespaldo(mes, tarea.getValue());
        });
        tarea.setOnFailed(e -> {
            bloquearBotonesNube(false);
            mostrarErrorNube(tarea.getException());
        });
        bloquearBotonesNube(true);
        new Thread(tarea, "ver-respaldo").start();
    }

    private void bloquearBotonesNube(boolean bloquear) {
        btnRespaldar.setDisable(bloquear);
        btnVerRespaldo.setDisable(bloquear);
    }

    private void mostrarRespaldo(YearMonth mes, List<MovimientoNube> filas) {
        TableView<MovimientoNube> tabla = new TableView<>(FXCollections.observableArrayList(filas));
        tabla.setPlaceholder(new Label("No hay nada respaldado de este mes."));
        tabla.getColumns().add(columnaNube("Fecha", 90, m ->
                LocalDate.parse(m.fecha()).format(FORMATO_FECHA)));
        tabla.getColumns().add(columnaNube("Tipo", 70, m -> "GASTO".equals(m.tipo()) ? "Gasto" : "Ingreso"));
        tabla.getColumns().add(columnaNube("Categoría", 110, MovimientoNube::categoria));
        tabla.getColumns().add(columnaNube("Monto (C$)", 90, m -> m.monto().toPlainString()));
        tabla.getColumns().add(columnaNube("Nota", 180, m -> m.nota() == null ? "" : m.nota()));
        tabla.setPrefSize(560, 360);

        Dialog<Void> dialogo = new Dialog<>();
        dialogo.setTitle("Respaldo en la nube");
        dialogo.setHeaderText("Lo que hay en Supabase de " + mes.format(FORMATO_MES) + " (" + filas.size() + ")");
        dialogo.getDialogPane().setContent(tabla);
        dialogo.getDialogPane().getButtonTypes().add(new ButtonType("Cerrar", ButtonBar.ButtonData.CANCEL_CLOSE));
        dialogo.showAndWait();
    }

    private TableColumn<MovimientoNube, String> columnaNube(String titulo, double ancho,
                                                           Function<MovimientoNube, String> valor) {
        TableColumn<MovimientoNube, String> columna = new TableColumn<>(titulo);
        columna.setPrefWidth(ancho);
        columna.setCellValueFactory(c -> new SimpleStringProperty(valor.apply(c.getValue())));
        return columna;
    }

    // traduce el error a algo que el usuario entienda
    private void mostrarErrorNube(Throwable error) {
        String texto;
        if (error instanceof SupabaseException se) {
            texto = switch (se.getCodigo()) {
                case SupabaseException.SIN_CONFIGURAR ->
                        "Falta configurar Supabase: poné SUPABASE_URL y SUPABASE_KEY en el archivo .env del proyecto.";
                case SupabaseException.SIN_CONEXION ->
                        "No se pudo conectar con Supabase. Revisá el internet o la SUPABASE_URL.";
                case 401 -> "Supabase rechazó la key (código 401). Revisá SUPABASE_KEY.";
                case 404 -> "No existe la tabla en Supabase (código 404). Corré supabase/respaldo.sql.";
                default -> "Supabase respondió con el código " + se.getCodigo() + ".";
            };
        } else {
            texto = "No se pudo completar el respaldo.";
        }
        if (error != null) {
            error.printStackTrace();
        }
        Alert alerta = new Alert(Alert.AlertType.ERROR, texto);
        alerta.setTitle("Respaldo en la nube");
        alerta.setHeaderText(null);
        alerta.showAndWait();
    }

    private void mostrarInfo(String titulo, String mensaje) {
        Alert alerta = new Alert(Alert.AlertType.INFORMATION, mensaje);
        alerta.setTitle(titulo);
        alerta.setHeaderText(null);
        alerta.showAndWait();
    }

    private Integer idUsuario() {
        return Sesion.getUsuario().getId();
    }

    private BigDecimal leerMonto() {
        try {
            BigDecimal monto = new BigDecimal(txtMonto.getText().trim().replace(",", ""));
            if (monto.signum() <= 0) {
                return null;
            }
            return monto.setScale(2, RoundingMode.HALF_UP);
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
                return "No te alcanza: en " + nombreMes(cambio.getKey()) + " te quedan C$ "
                        + dinero(disponible.max(BigDecimal.ZERO)) + " y con este cambio quedarías en C$ "
                        + dinero(despues) + ". Bajá el monto o subí el presupuesto.";
            }
        }
        return null;
    }

    private static BigDecimal efecto(TipoMovimiento tipo, BigDecimal monto) {
        return tipo == TipoMovimiento.INGRESO ? monto : monto.negate();
    }

    private static String dinero(BigDecimal monto) {
        return monto.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String nombreMes(YearMonth mes) {
        return mes.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("es")));
    }

    private void mostrarAviso(String mensaje) {
        Alert alerta = new Alert(Alert.AlertType.WARNING, mensaje);
        alerta.setHeaderText(null);
        alerta.showAndWait();
    }
}