package com.example.trackly.servicio.web;

// Error al hablar con Supabase. codigo = código HTTP, o uno de los negativos de abajo.
public class SupabaseException extends RuntimeException {

    public static final int SIN_CONFIGURAR = -1;   // faltan SUPABASE_URL o SUPABASE_KEY
    public static final int SIN_CONEXION = -2;     // no hubo respuesta (internet, timeout)

    private final int codigo;
    private final String cuerpo;

    public SupabaseException(int codigo, String cuerpo) {
        super(codigo > 0 ? "Supabase respondió " + codigo + ": " + cuerpo : cuerpo);
        this.codigo = codigo;
        this.cuerpo = cuerpo;
    }

    public int getCodigo() { return codigo; }
    public String getCuerpo() { return cuerpo; }
}
