package com.example.trackly.servicio.web;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;

// Lo que se guarda en la tabla respaldo_movimientos de Supabase.
// Los nombres son iguales a las columnas para que Gson los pase directo.
// idLocal es el id del movimiento en bdtrackly: con eso no se duplica si se respalda dos veces.
public record MovimientoNube(@SerializedName("id_local") Integer idLocal, String correo, String mes,
                             String fecha, String tipo, String categoria, BigDecimal monto, String nota) {
}
