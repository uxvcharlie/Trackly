package com.example.trackly.controller;

import com.example.trackly.Moneda;
import com.example.trackly.Tema;
import com.example.trackly.TracklyApplication;
import com.example.trackly.dao.UsuarioDAO;
import com.example.trackly.database.Sesion;
import com.example.trackly.model.Usuario;
import com.example.trackly.servicio.ValidadorClave;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Optional;

public class LoginController {

    private enum Modo { LOGIN, REGISTRO, ACTUALIZAR_CLAVE }

    @FXML private TextField txtCorreo;
    @FXML private PasswordField txtClave;
    @FXML private PasswordField txtConfirmarClave;
    @FXML private TextField txtNombre;
    @FXML private TextField txtPresupuesto;
    @FXML private Label lblTitulo;
    @FXML private Label lblAvisoActualizacion;
    @FXML private Label lblMensaje;
    @FXML private Label lblAyudaClave;
    @FXML private Button btnAccion;
    @FXML private Button btnTema;
    @FXML private Hyperlink lnkCambiar;
    @FXML private VBox cajaRegistro;

    private Modo modo = Modo.LOGIN;
    private Usuario usuarioPendiente;

    @FXML
    private void initialize() {
        lblAyudaClave.setText(ValidadorClave.REGLA_RESUMEN);
        btnTema.setText(Tema.etiquetaBoton());
        txtClave.textProperty().addListener((obs, vieja, nueva) -> marcarError(txtClave, false));
        txtConfirmarClave.textProperty().addListener((obs, vieja, nueva) -> marcarError(txtConfirmarClave, false));
        actualizarModo();
    }

    @FXML
    private void cambiarTema() {
        Tema.alternar();
        btnTema.setText(Tema.etiquetaBoton());
    }

    @FXML
    private void cambiarModo() {
        if (modo == Modo.ACTUALIZAR_CLAVE) {
            usuarioPendiente = null;
            txtClave.clear();
            txtConfirmarClave.clear();
            modo = Modo.LOGIN;
        } else {
            modo = (modo == Modo.REGISTRO) ? Modo.LOGIN : Modo.REGISTRO;
        }
        lblMensaje.setText("");
        txtConfirmarClave.clear();
        limpiarErroresClave();
        actualizarModo();
    }

    private void actualizarModo() {
        boolean esRegistro = modo == Modo.REGISTRO;
        boolean esActualizacion = modo == Modo.ACTUALIZAR_CLAVE;

        mostrar(lblAvisoActualizacion, esActualizacion);
        mostrar(cajaRegistro, esRegistro);
        mostrar(txtCorreo, !esActualizacion);
        mostrar(txtConfirmarClave, esActualizacion);
        mostrar(lblAyudaClave, esRegistro || esActualizacion);

        if (esActualizacion) {
            lblTitulo.setText("Actualizar clave");
            lblAvisoActualizacion.setText("Tu cuenta (" + usuarioPendiente.getCorreo()
                    + ") usa una clave que no cumple los requisitos actuales de seguridad. Creá una nueva para continuar.");
            txtClave.setPromptText("Nueva clave");
            btnAccion.setText("Guardar y entrar");
            lnkCambiar.setText("Cancelar y volver");
        } else if (esRegistro) {
            lblTitulo.setText("Crear cuenta");
            txtPresupuesto.setPromptText("Presupuesto del mes en " + Moneda.simbolo() + " (opcional)");
            txtClave.setPromptText("Clave");
            btnAccion.setText("Registrarme");
            lnkCambiar.setText("Ya tengo cuenta");
        } else {
            lblTitulo.setText("Iniciar sesión");
            txtClave.setPromptText("Clave");
            btnAccion.setText("Entrar");
            lnkCambiar.setText("No tengo cuenta, crear una");
        }
    }

    @FXML
    private void accionClave() {
        if (modo == Modo.ACTUALIZAR_CLAVE && txtConfirmarClave.getText().isEmpty()) {
            txtConfirmarClave.requestFocus();
            return;
        }
        accion();
    }

    @FXML
    private void accion() {
        limpiarErroresClave();
        if (modo == Modo.ACTUALIZAR_CLAVE) {
            actualizarClavePendiente();
            return;
        }

        String correo = txtCorreo.getText().trim();
        String clave = txtClave.getText();   // nunca .trim(): se permiten espacios en la clave

        if (correo.isEmpty() || !correo.contains("@")) {
            error("Escribí un correo válido.");
            return;
        }

        final Modo modoActual = modo;
        Task<Usuario> tarea;
        if (modoActual == Modo.REGISTRO) {
            Optional<String> errorClave = ValidadorClave.mensajeError(clave);
            if (errorClave.isPresent()) {
                marcarError(txtClave, true);
                error(errorClave.get());
                return;
            }
            String nombre = txtNombre.getText().trim();
            if (nombre.isEmpty()) {
                error("Escribí tu nombre.");
                return;
            }
            BigDecimal presupuesto;
            try {
                String texto = txtPresupuesto.getText().trim().replace(",", "");
                BigDecimal visible = texto.isEmpty() ? BigDecimal.ZERO : new BigDecimal(texto);
                if (visible.signum() < 0) {
                    throw new NumberFormatException();
                }
                presupuesto = Moneda.aBase(visible);
                if (!Moneda.esValidoEnBase(presupuesto, true)) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException e) {
                error("El presupuesto debe ser un número mayor o igual a 0 (máximo "
                        + Moneda.formatear(Moneda.MAX_MONTO_BD) + ").");
                return;
            }
            final BigDecimal p = presupuesto;
            tarea = new Task<>() {
                @Override
                protected Usuario call() {
                    return UsuarioDAO.registrar(nombre, correo, clave, p);
                }
            };
        } else {
            if (clave.isEmpty()) {
                marcarError(txtClave, true);
                error("Escribí tu clave.");
                return;
            }
            tarea = new Task<>() {
                @Override
                protected Usuario call() {
                    return UsuarioDAO.login(correo, clave);
                }
            };
        }

        // La consulta corre en otro hilo para que la ventana no se congele
        setControlesDeshabilitados(true);
        lblMensaje.setText("Conectando...");
        tarea.setOnSucceeded(e -> {
            setControlesDeshabilitados(false);
            Usuario u = tarea.getValue();
            if (u == null) {
                error("Correo o clave incorrectos.");
                return;
            }
            // Si una cuenta vieja entró con una clave que no cumple la política actual,
            // se obliga a actualizarla antes de abrir la sesión.
            if (modoActual == Modo.LOGIN && !ValidadorClave.esValida(clave)) {
                usuarioPendiente = u;
                modo = Modo.ACTUALIZAR_CLAVE;
                txtClave.clear();
                txtConfirmarClave.clear();
                lblMensaje.setText("");
                limpiarErroresClave();
                actualizarModo();
                txtClave.requestFocus();
                return;
            }
            txtClave.clear();
            abrirPrincipal(u);
        });
        tarea.setOnFailed(e -> {
            setControlesDeshabilitados(false);
            Throwable causa = tarea.getException();
            if (causa instanceof IllegalArgumentException) {
                marcarError(txtClave, true);
                error(causa.getMessage());
            } else if (modoActual == Modo.REGISTRO && String.valueOf(causa).contains("unique")) {
                error("Ese correo ya está registrado.");
            } else {
                error("No se pudo conectar con la base de datos. Revisá PostgreSQL y DB_PASSWORD.");
                causa.printStackTrace();
            }
        });
        Thread hilo = new Thread(tarea);
        hilo.setDaemon(true);
        hilo.start();
    }

    private void actualizarClavePendiente() {
        if (usuarioPendiente == null) {
            modo = Modo.LOGIN;
            actualizarModo();
            return;
        }

        String nuevaClave = txtClave.getText();
        String confirmacion = txtConfirmarClave.getText();

        Optional<String> errorClave = ValidadorClave.mensajeError(nuevaClave);
        if (errorClave.isPresent()) {
            marcarError(txtClave, true);
            error(errorClave.get());
            return;
        }
        if (!nuevaClave.equals(confirmacion)) {
            marcarError(txtConfirmarClave, true);
            error("Las claves no coinciden.");
            return;
        }

        Usuario destino = usuarioPendiente;
        Task<Integer> tarea = new Task<>() {
            @Override
            protected Integer call() {
                return UsuarioDAO.actualizarClave(destino.getId(), nuevaClave);
            }
        };

        setControlesDeshabilitados(true);
        lblMensaje.setText("Actualizando clave...");
        tarea.setOnSucceeded(e -> {
            setControlesDeshabilitados(false);
            Integer filas = tarea.getValue();
            if (filas == null || filas != 1) {
                error("No se pudo actualizar la clave.");
                return;
            }
            usuarioPendiente = null;
            txtClave.clear();
            txtConfirmarClave.clear();
            abrirPrincipal(destino);
        });
        tarea.setOnFailed(e -> {
            setControlesDeshabilitados(false);
            Throwable causa = tarea.getException();
            if (causa instanceof IllegalArgumentException) {
                marcarError(txtClave, true);
                error(causa.getMessage());
            } else {
                error("No se pudo actualizar la clave en la base de datos.");
                causa.printStackTrace();
            }
        });
        Thread hilo = new Thread(tarea);
        hilo.setDaemon(true);
        hilo.start();
    }

    private void abrirPrincipal(Usuario u) {
        Sesion.iniciar(u);
        try {
            TracklyApplication.mostrar((Stage) btnAccion.getScene().getWindow(), "principal.fxml", "Trackly");
        } catch (IOException ex) {
            error("No se pudo abrir la pantalla principal.");
        }
    }

    private void setControlesDeshabilitados(boolean deshabilitado) {
        btnAccion.setDisable(deshabilitado);
        lnkCambiar.setDisable(deshabilitado);
    }

    private void limpiarErroresClave() {
        marcarError(txtClave, false);
        marcarError(txtConfirmarClave, false);
    }

    private static void marcarError(Control campo, boolean mal) {
        campo.getStyleClass().remove("campo-error");
        if (mal) {
            campo.getStyleClass().add("campo-error");
        }
    }

    private static void mostrar(Node nodo, boolean visible) {
        nodo.setVisible(visible);
        nodo.setManaged(visible);
    }

    private void error(String texto) {
        lblMensaje.setText(texto);
    }
}
