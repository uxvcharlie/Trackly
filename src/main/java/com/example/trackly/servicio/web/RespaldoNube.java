package com.example.trackly.servicio.web;

import com.example.trackly.dao.MovimientoDAO;
import com.example.trackly.model.Movimiento;
import com.example.trackly.model.Usuario;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

// Respaldo en la nube de Finanzas: sube (POST) y trae (GET) los movimientos de un mes.
public class RespaldoNube {

    private static final String TABLA = "respaldo_movimientos";
    private static final int LOTE = 500;      // filas por POST
    private static final int PAGINA = 1000;   // el máximo de filas que Supabase devuelve por consulta

    private final SupabaseCliente cliente;
    // serializeNulls: si una nota es null igual manda "nota": null, porque PostgREST
    // pide que todas las filas del arreglo traigan las mismas columnas
    private final Gson gson = new GsonBuilder().serializeNulls().create();

    public RespaldoNube(SupabaseCliente cliente) {
        this.cliente = cliente;
    }

    // POST de un mes (lo usa la carga masiva)
    public int respaldar(Usuario usuario, YearMonth mes) {
        return respaldarRango(usuario, mes.atDay(1), mes.atEndOfMonth());
    }

    // POST: sube los movimientos entre dos fechas. Devuelve cuántos subió.
    // Van por lotes de 500 (un POST por lote) para no mandar un JSON gigante si son miles.
    // Si un movimiento ya estaba respaldado, Supabase lo actualiza en vez de repetirlo (upsert).
    public int respaldarRango(Usuario usuario, LocalDate desde, LocalDate hasta) {
        List<Movimiento> movimientos = MovimientoDAO.listarTodos(usuario.getId(),
                new MovimientoDAO.Filtro(desde, hasta, null, null, null, null));
        List<MovimientoNube> filas = new ArrayList<>();
        for (Movimiento m : movimientos) {
            filas.add(new MovimientoNube(m.getId(), usuario.getCorreo(), YearMonth.from(m.getFecha()).toString(),
                    m.getFecha().toString(), m.getTipo().name(), m.getCategoria().getNombre(), m.getMonto(), m.getNota()));
        }
        for (int inicio = 0; inicio < filas.size(); inicio += LOTE) {
            List<MovimientoNube> lote = filas.subList(inicio, Math.min(inicio + LOTE, filas.size()));
            cliente.post(TABLA, gson.toJson(lote), "correo,id_local");
        }
        return filas.size();
    }

    /** Una página de la consulta y el total de filas que hay en Supabase con esos filtros. */
    public record PaginaNube(List<MovimientoNube> filas, long total) {
    }

    // GET de UNA página (la ventana Consultar respaldo): con un millón de filas solo trae las que se ven.
    public PaginaNube traerPagina(Usuario usuario, LocalDate desde, LocalDate hasta, int offset, int limite) {
        SupabaseCliente.Pagina respuesta = cliente.getPagina(TABLA, filtrosRango(usuario, desde, hasta)
                + "&limit=" + limite + "&offset=" + offset);
        List<MovimientoNube> filas = gson.fromJson(respuesta.cuerpo(),
                new TypeToken<List<MovimientoNube>>() { }.getType());
        return new PaginaNube(filas == null ? List.of() : filas, respuesta.total());
    }

    private static String filtrosRango(Usuario usuario, LocalDate desde, LocalDate hasta) {
        return "correo=eq." + URLEncoder.encode(usuario.getCorreo(), StandardCharsets.UTF_8)
                + "&fecha=gte." + desde          // fecha >= desde
                + "&fecha=lte." + hasta          // fecha <= hasta
                + "&select=id_local,correo,mes,fecha,tipo,categoria,monto,nota"
                + "&order=fecha.asc,id_local.asc";
    }

    // GET: trae lo respaldado de ese usuario y ese mes, ordenado por fecha
    public List<MovimientoNube> traer(Usuario usuario, YearMonth mes) {
        return traerRango(usuario, mes.atDay(1), mes.atEndOfMonth());
    }

    // GET: trae lo respaldado entre dos fechas (las dos incluidas), ordenado por fecha.
    // Supabase devuelve como mucho 1000 filas por consulta, así que se pide por páginas
    // (limit + offset) hasta que una página venga vacía.
    public List<MovimientoNube> traerRango(Usuario usuario, LocalDate desde, LocalDate hasta) {
        List<MovimientoNube> todas = new ArrayList<>();
        int offset = 0;
        while (true) {
            String filtros = filtrosRango(usuario, desde, hasta) + "&limit=" + PAGINA + "&offset=" + offset;
            List<MovimientoNube> pagina = gson.fromJson(cliente.get(TABLA, filtros),
                    new TypeToken<List<MovimientoNube>>() { }.getType());
            if (pagina == null || pagina.isEmpty()) {
                return todas;
            }
            todas.addAll(pagina);
            offset += pagina.size();
        }
    }
}
