package com.example.trackly.controller;

import com.example.trackly.Moneda;
import com.example.trackly.Tema;
import com.example.trackly.dao.ClaseDAO;
import com.example.trackly.dao.ClaseDAO.ClaseConGasto;
import com.example.trackly.database.Sesion;
import com.example.trackly.model.Clase;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

public class HorarioController {

    @FXML private ComboBox<YearMonth> cmbMes;
    @FXML private Label lblTotal;

    @FXML private TableView<ClaseConGasto> tblClases;
    @FXML private TableColumn<ClaseConGasto, String> colDia;
    @FXML private TableColumn<ClaseConGasto, String> colHora;
    @FXML private TableColumn<ClaseConGasto, String> colMateria;
    @FXML private TableColumn<ClaseConGasto, String> colAula;
    @FXML private TableColumn<ClaseConGasto, String> colGastado;

    @FXML private ComboBox<DayOfWeek> cmbDia;
    @FXML private HoraController horaInicioController;   // fx:id="horaInicio" + "Controller"
    @FXML private HoraController horaFinController;
    @FXML private TextField txtMateria;
    @FXML private TextField txtAula;
    @FXML private Button btnBorrar;
    @FXML private Label lblMensaje;

    private static final Locale ES = Locale.of("es", "NI");
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FORMATO_MES = DateTimeFormatter.ofPattern("MMMM yyyy", ES);

    private ClaseConGasto seleccionada;

    @FXML
    private void initialize() {
        configurarTabla();
        cargarCombos();
        horaInicioController.setAlCambiar(this::validarRangoHoras);
        horaFinController.setAlCambiar(this::validarRangoHoras);
        refrescarMoneda();
        nuevo();
    }

    private void validarRangoHoras() {
        horaInicioController.limpiarAvisoExterno();
        horaFinController.limpiarAvisoExterno();
        LocalTime inicio = horaInicioController.leerSiCompleta();
        LocalTime fin = horaFinController.leerSiCompleta();
        if (inicio != null && fin != null && !fin.isAfter(inicio)) {
            horaFinController.avisar("Tiene que ser después de la hora de inicio.");
        }
    }

    private void configurarTabla() {
        colDia.setCellValueFactory(c ->
                new SimpleStringProperty(nombreDia(DayOfWeek.of(c.getValue().dia()))));
        colHora.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().horaInicio().format(FORMATO_HORA) + " - " + c.getValue().horaFin().format(FORMATO_HORA)));
        colMateria.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().materia()));
        colAula.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().aula() == null ? "—" : c.getValue().aula()));
        colGastado.setCellValueFactory(c ->
                new SimpleStringProperty(Moneda.formatearNumero(c.getValue().gastado())));

        colMateria.setCellFactory(Celdas.conTooltip());
        colAula.setCellFactory(Celdas.conTooltip());

        tblClases.getSelectionModel().selectedItemProperty().addListener((obs, vieja, nueva) -> {
            if (nueva != null) {
                cargarEnFormulario(nueva);
                lblMensaje.setText("");
            }
        });
        btnBorrar.disableProperty().bind(tblClases.getSelectionModel().selectedItemProperty().isNull());
    }

    private void cargarCombos() {
        cmbDia.setItems(FXCollections.observableArrayList(DayOfWeek.values()));
        cmbDia.setConverter(new StringConverter<>() {
            @Override
            public String toString(DayOfWeek dia) {
                return dia == null ? "" : nombreDia(dia);
            }

            @Override
            public DayOfWeek fromString(String texto) {
                return null;
            }
        });

        ObservableList<YearMonth> meses = FXCollections.observableArrayList();
        YearMonth actual = YearMonth.now();
        for (int i = 0; i < 12; i++) {
            meses.add(actual.minusMonths(i));
        }
        cmbMes.setItems(meses);
        cmbMes.setConverter(new StringConverter<>() {
            @Override
            public String toString(YearMonth mes) {
                return mes == null ? "" : mes.format(FORMATO_MES);
            }

            @Override
            public YearMonth fromString(String texto) {
                return null;
            }
        });
        cmbMes.setValue(actual);
    }

    /** Se llama al abrir la pestaña: el "Gastado" de cada clase cambia cuando se guarda un gasto en Finanzas. */
    public void recargar() {
        refrescarMoneda();
    }

    /** Se llama al cambiar la moneda o las tasas de cambio desde la barra superior. */
    public void refrescarMoneda() {
        colGastado.setText("Gastado (" + Moneda.simbolo() + ")");
        cargarClases();
    }

    private void cargarClases() {
        YearMonth mes = cmbMes.getValue() == null ? YearMonth.now() : cmbMes.getValue();
        List<ClaseConGasto> clases = ClaseDAO.listarConGasto(idUsuario(), mes);
        tblClases.setItems(FXCollections.observableArrayList(clases));

        BigDecimal total = BigDecimal.ZERO;
        for (ClaseConGasto c : clases) {
            total = total.add(c.gastado());
        }
        lblTotal.setText("Gastado en clases: " + Moneda.formatear(total));
    }

    private void cargarEnFormulario(ClaseConGasto c) {
        seleccionada = c;
        cmbDia.setValue(DayOfWeek.of(c.dia()));
        horaInicioController.setHora(c.horaInicio());
        horaFinController.setHora(c.horaFin());
        txtMateria.setText(c.materia());
        txtAula.setText(c.aula() == null ? "" : c.aula());
    }

    @FXML
    private void cambiarMes() {
        cargarClases();
    }

    @FXML
    private void nuevo() {
        seleccionada = null;
        tblClases.getSelectionModel().clearSelection();
        cmbDia.setValue(null);
        horaInicioController.limpiar();
        horaFinController.limpiar();
        txtMateria.clear();
        txtAula.clear();
    }

    @FXML
    private void guardar() {
        DayOfWeek dia = cmbDia.getValue();
        String materia = txtMateria.getText().trim();
        String aula = txtAula.getText().trim();

        if (dia == null || materia.isEmpty()) {
            mostrarAviso("Completá el día y la materia.");
            return;
        }
        LocalTime inicio = horaInicioController.getHora();   // cada campo valida y marca lo suyo
        LocalTime fin = horaFinController.getHora();
        if (inicio == null) {
            horaInicioController.enfocarError();
            return;
        }
        if (fin == null) {
            horaFinController.enfocarError();
            return;
        }
        if (!fin.isAfter(inicio)) {
            horaFinController.avisar("Tiene que ser después de la hora de inicio.");
            horaFinController.enfocarError();
            return;
        }
        if (materia.length() > 80) {
            mostrarAviso("La materia no puede pasar de 80 caracteres.");
            return;
        }
        if (aula.length() > 30) {
            mostrarAviso("El aula no puede pasar de 30 caracteres.");
            return;
        }

        Integer idExcluir = seleccionada == null ? null : seleccionada.id();
        String aulaFinal = aula.isEmpty() ? null : aula;

        try {
            if (ClaseDAO.hayChoque(idUsuario(), dia.getValue(), inicio, fin, idExcluir)) {
                horaInicioController.avisar("Se cruza con otra clase.");
                mostrarAviso("Esa hora se cruza con otra clase del " + nombreDia(dia).toLowerCase(ES) + ".");
                return;
            }
            if (seleccionada == null) {
                ClaseDAO.guardar(new Clase(Sesion.getUsuario(), dia.getValue(), inicio, fin, materia, aulaFinal));
            } else {
                ClaseDAO.actualizar(seleccionada.id(), idUsuario(), dia.getValue(), inicio, fin, materia, aulaFinal);
            }
            boolean eraNueva = seleccionada == null;
            cargarClases();
            nuevo();
            exito(eraNueva ? "Clase guardada." : "Cambios guardados.");
        } catch (RuntimeException e) {
            mostrarAviso("No se pudo guardar la clase.");
            e.printStackTrace();
        }
    }

    @FXML
    private void borrar() {
        if (seleccionada == null) {
            mostrarAviso("Seleccioná una clase de la tabla.");
            return;
        }
        Alert confirmar = new Alert(Alert.AlertType.CONFIRMATION,
                "¿Borrar " + seleccionada.materia() + "? Los gastos ligados a esta clase se quedan, pero sin clase.",
                ButtonType.YES, ButtonType.NO);
        confirmar.setHeaderText(null);
        Tema.aplicar(confirmar);
        if (confirmar.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) {
            return;
        }
        try {
            ClaseDAO.borrar(seleccionada.id(), idUsuario());
            cargarClases();
            nuevo();
            exito("Clase borrada.");
        } catch (RuntimeException e) {
            mostrarAviso("No se pudo borrar la clase.");
            e.printStackTrace();
        }
    }

    private Integer idUsuario() {
        return Sesion.getUsuario().getId();
    }

    private static String nombreDia(DayOfWeek dia) {
        String nombre = dia.getDisplayName(TextStyle.FULL, ES);
        return nombre.substring(0, 1).toUpperCase(ES) + nombre.substring(1);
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
