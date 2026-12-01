package com.example.trackly.servicio.web;

import com.example.trackly.database.Configuracion;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

// Cliente sencillo para la API REST de Supabase (PostgREST). Solo GET y POST.
public class SupabaseCliente {

    private static final Duration TIEMPO_ESPERA = Duration.ofSeconds(10);

    private final String url;
    private final String key;
    private final HttpClient http;

    public SupabaseCliente(String url, String key) {
        if (url == null || url.isBlank() || key == null || key.isBlank()) {
            throw new SupabaseException(SupabaseException.SIN_CONFIGURAR,
                    "Faltan SUPABASE_URL y SUPABASE_KEY (en el .env o como variables de entorno).");
        }
        // si la URL viene con / al final se lo quitamos para no armar //rest
        this.url = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
        this.key = key;
        this.http = HttpClient.newBuilder().connectTimeout(TIEMPO_ESPERA).build();
    }

    // igual que JPAUtil con DB_PASSWORD: las claves salen del entorno o del .env, nunca del código
    public static SupabaseCliente desdeEntorno() {
        return new SupabaseCliente(Configuracion.get("SUPABASE_URL"), Configuracion.get("SUPABASE_KEY"));
    }

    // POST /rest/v1/{tabla}: inserta las filas que vienen en el JSON. Supabase responde 201
    // (o 200 cuando el upsert solo actualizó filas que ya estaban).
    public void post(String tabla, String json) {
        post(tabla, json, null);
    }

    // Igual, pero si ya existe una fila con las mismas columnas de conflicto la actualiza (upsert)
    public void post(String tabla, String json, String columnasConflicto) {
        String prefer = "return=minimal";
        String filtros = null;
        if (columnasConflicto != null) {
            prefer += ",resolution=merge-duplicates";
            filtros = "on_conflict=" + columnasConflicto;
        }
        HttpRequest peticion = base(tabla, filtros)
                .header("Content-Type", "application/json")
                .header("Prefer", prefer)
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        enviar(peticion, 201, 200);
    }

    // GET /rest/v1/{tabla}?{filtros}: devuelve el arreglo JSON tal como lo manda Supabase. Responde 200.
    public String get(String tabla, String filtros) {
        HttpRequest peticion = base(tabla, filtros)
                .header("Accept", "application/json")
                .GET()
                .build();
        return enviar(peticion, 200);
    }

    /** Respuesta de un GET paginado: el JSON de la página y cuántas filas hay en total con esos filtros. */
    public record Pagina(String cuerpo, long total) {
    }

    // GET con "Prefer: count=exact": Supabase manda en la cabecera Content-Range el total,
    // por ejemplo "0-199/1000" (filas 0 a 199 de 1000), sin tener que traer las 1000.
    public Pagina getPagina(String tabla, String filtros) {
        HttpRequest peticion = base(tabla, filtros)
                .header("Accept", "application/json")
                .header("Prefer", "count=exact")
                .GET()
                .build();
        HttpResponse<String> respuesta = enviarCompleto(peticion, 200, 206);
        String rango = respuesta.headers().firstValue("Content-Range").orElse("*/0");
        String total = rango.substring(rango.indexOf('/') + 1);
        return new Pagina(respuesta.body(), "*".equals(total) ? -1 : Long.parseLong(total));
    }

    private HttpRequest.Builder base(String tabla, String filtros) {
        String direccion = url + "/rest/v1/" + tabla + (filtros == null ? "" : "?" + filtros);
        return HttpRequest.newBuilder(URI.create(direccion))
                .timeout(TIEMPO_ESPERA)
                .header("apikey", key)
                .header("Authorization", "Bearer " + key);
    }

    private String enviar(HttpRequest peticion, int... codigosEsperados) {
        return enviarCompleto(peticion, codigosEsperados).body();
    }

    private HttpResponse<String> enviarCompleto(HttpRequest peticion, int... codigosEsperados) {
        try {
            HttpResponse<String> respuesta =
                    http.send(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            for (int codigo : codigosEsperados) {
                if (respuesta.statusCode() == codigo) {
                    return respuesta;
                }
            }
            throw new SupabaseException(respuesta.statusCode(), respuesta.body());
        } catch (IOException e) {
            throw new SupabaseException(SupabaseException.SIN_CONEXION,
                    "No se pudo conectar con Supabase: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SupabaseException(SupabaseException.SIN_CONEXION, "Se canceló la conexión.");
        }
    }
}
