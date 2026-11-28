package com.example.trackly.database;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Lee las claves (DB_PASSWORD, SUPABASE_URL, SUPABASE_KEY).
// Primero busca la variable de entorno; si no está, la busca en el archivo .env
// de la carpeta del proyecto. El .env está en .gitignore: nunca se sube al repo.
public final class Configuracion {

    private static Map<String, String> archivoEnv;

    private Configuracion() {
    }

    public static String get(String nombre) {
        String valor = System.getenv(nombre);
        if (valor != null && !valor.isBlank()) {
            return valor;
        }
        return leerEnv().get(nombre);
    }

    private static synchronized Map<String, String> leerEnv() {
        if (archivoEnv == null) {
            archivoEnv = new HashMap<>();
            Path ruta = Path.of(".env");
            if (Files.exists(ruta)) {
                try {
                    List<String> lineas = Files.readAllLines(ruta, StandardCharsets.UTF_8);
                    for (String linea : lineas) {
                        linea = linea.trim();
                        // se saltan comentarios y líneas vacías
                        if (linea.isEmpty() || linea.startsWith("#") || !linea.contains("=")) {
                            continue;
                        }
                        int igual = linea.indexOf('=');
                        String clave = linea.substring(0, igual).trim();
                        String valor = linea.substring(igual + 1).trim();
                        // por si alguien puso el valor entre comillas
                        if (valor.length() >= 2 && valor.startsWith("\"") && valor.endsWith("\"")) {
                            valor = valor.substring(1, valor.length() - 1);
                        }
                        archivoEnv.put(clave, valor);
                    }
                } catch (IOException e) {
                    System.err.println("No se pudo leer el .env: " + e.getMessage());
                }
            }
        }
        return archivoEnv;
    }
}
