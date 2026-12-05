module com.example.trackly {
    requires javafx.controls;
    requires javafx.fxml;
    requires jakarta.persistence;
    requires org.hibernate.orm.core;
    requires jbcrypt;
    requires java.sql;                      // Connection que Hibernate le presta al reporte
    requires net.sf.jasperreports.core;     // reporte mensual en PDF
    requires java.desktop;                  // el visor de Jasper (JasperViewer) es una ventana Swing
    requires java.net.http;                 // HttpClient para la API REST de Supabase
    requires java.prefs;                    // recuerda el tema elegido (oscuro o claro)
    requires com.google.gson;               // pasar los movimientos a JSON y de vuelta

    opens com.example.trackly.model to org.hibernate.orm.core;   // sin esto Hibernate no puede llenar los campos
    opens com.example.trackly.controller to javafx.fxml;         // para que el FXML encuentre los @FXML
    opens com.example.trackly.servicio.web to com.google.gson;   // Gson lee y llena el record MovimientoNube
    exports com.example.trackly;
}
