package com.example.trackly.servicio.web;

import com.example.trackly.dao.MovimientoDAO;
import com.example.trackly.model.Movimiento;
import com.example.trackly.model.Usuario;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

// Respaldo en la nube de Finanzas: sube (POST) y trae (GET) los movimientos de un mes.
public class RespaldoNube {

    private static final String TABLA = "respaldo_movimientos";

    private final SupabaseCliente cliente;
    // serializeNulls: si una nota es null igual manda "nota": null, porque PostgREST
    // pide que todas las filas del arreglo traigan las mismas columnas
    private final Gson gson = new GsonBuilder().serializeNulls().create();

    public RespaldoNube(SupabaseCliente cliente) {
        this.cliente = cliente;
    }

    // POST: manda todos los movimientos del mes en un solo arreglo JSON. Devuelve cuántos subió.
    // Si un movimiento ya estaba respaldado, Supabase lo actualiza en vez de repetirlo.
    public int respaldar(Usuario usuario, YearMonth mes) {
        List<Movimiento> movimientos = MovimientoDAO.listar(usuario.getId(), mes, null);
        if (movimientos.isEmpty()) {
            return 0;
        }
        List<MovimientoNube> filas = new ArrayList<>();
        for (Movimiento m : movimientos) {
            filas.add(new MovimientoNube(m.getId(), usuario.getCorreo(), mes.toString(), m.getFecha().toString(),
                    m.getTipo().name(), m.getCategoria().getNombre(), m.getMonto(), m.getNota()));
        }
        cliente.post(TABLA, gson.toJson(filas), "correo,id_local");
        return filas.size();
    }

    // GET: trae lo respaldado de ese usuario y ese mes, ordenado por fecha
    public List<MovimientoNube> traer(Usuario usuario, YearMonth mes) {
        String filtros = "correo=eq." + URLEncoder.encode(usuario.getCorreo(), StandardCharsets.UTF_8)
                + "&mes=eq." + mes
                + "&select=id_local,correo,mes,fecha,tipo,categoria,monto,nota"
                + "&order=fecha.asc";
        String json = cliente.get(TABLA, filtros);
        List<MovimientoNube> filas = gson.fromJson(json, new TypeToken<List<MovimientoNube>>() { }.getType());
        return filas == null ? List.of() : filas;
    }
}
