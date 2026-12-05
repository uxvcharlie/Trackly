package com.example.trackly.herramientas;

import com.example.trackly.dao.MovimientoDAO;
import com.example.trackly.dao.UsuarioDAO;
import com.example.trackly.database.JPAUtil;
import com.example.trackly.model.Categoria;
import com.example.trackly.model.Movimiento;
import com.example.trackly.model.TipoMovimiento;
import com.example.trackly.model.Usuario;
import com.example.trackly.servicio.web.RespaldoNube;
import com.example.trackly.servicio.web.SupabaseCliente;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Carga masiva para probar el servicio web con muchos datos.
 *
 * 1. Crea en bdtrackly el usuario demo@trackly.local (clave Demo@1234), si no existe.
 * 2. Le genera 1000 movimientos de diciembre 2025 a noviembre 2026 (solo si todavía no tiene ninguno).
 * 3. Los sube a Supabase mes por mes con el mismo POST del botón "Respaldar en la nube".
 * 4. Los vuelve a traer con el GET por rango y cuenta cuántos hay en la nube.
 *
 * Se corre una sola vez con el main de esta clase (desde IntelliJ: clic derecho, Run).
 * Si se vuelve a correr no duplica nada: no genera de nuevo y el upsert solo actualiza.
 */
public class CargaMasiva {

    private static final String CORREO = "demo@trackly.local";
    private static final String CLAVE = "Demo@1234";
    private static final BigDecimal PRESUPUESTO = new BigDecimal("13000.00");
    private static final int TOTAL = 1000;
    private static final YearMonth PRIMER_MES = YearMonth.of(2025, 12);
    private static final YearMonth ULTIMO_MES = YearMonth.of(2026, 11);

    /** Una clase de gasto: categoría, qué tan seguido sale (peso), rango de montos y notas posibles. */
    private record TipoGasto(String categoria, int peso, int minimo, int maximo, String... notas) {
    }

    private static final List<TipoGasto> GASTOS = List.of(
            new TipoGasto("Comida", 40, 40, 180, "Almuerzo", "Desayuno", "Cena", "Merienda", "Café", "Comida rápida", "Supermercado"),
            new TipoGasto("Transporte", 25, 10, 80, "Bus", "Taxi", "Uber", "Pasaje ida y vuelta"),
            new TipoGasto("Estudio", 10, 30, 400, "Fotocopias", "Impresiones", "Cuaderno", "Libro", "Material de laboratorio", "Curso en línea"),
            new TipoGasto("Salidas", 12, 100, 600, "Cine", "Salida con amigos", "Cumpleaños", "Concierto", "Cena fuera"),
            new TipoGasto("Servicios", 5, 100, 800, "Recarga del celular", "Internet", "Plan de datos", "Streaming"),
            new TipoGasto("Otros", 8, 30, 350, "Farmacia", "Ropa", "Regalo", "Corte de pelo", "Artículos de limpieza"));

    private static final String[] INGRESOS_EXTRA = {"Venta de ropa usada", "Regalo de cumpleaños", "Trabajo de diseño",
            "Clases particulares", "Reembolso"};

    public static void main(String[] args) {
        try {
            Usuario usuario = buscarOCrearUsuario();
            long yaTiene = contarMovimientos(usuario.getId());
            if (yaTiene == 0) {
                List<Movimiento> movimientos = generar(usuario);
                guardarTodos(movimientos);
                System.out.println("Se guardaron " + movimientos.size() + " movimientos en bdtrackly.");
            } else {
                System.out.println(CORREO + " ya tiene " + yaTiene + " movimientos: no se generan de nuevo.");
            }

            // POST: el mismo respaldo del botón, un mes a la vez
            RespaldoNube nube = new RespaldoNube(SupabaseCliente.desdeEntorno());
            int subidos = 0;
            for (YearMonth mes = PRIMER_MES; !mes.isAfter(ULTIMO_MES); mes = mes.plusMonths(1)) {
                int delMes = nube.respaldar(usuario, mes);
                subidos += delMes;
                System.out.println("POST " + mes + ": " + delMes + " movimientos");
            }
            System.out.println("Total enviado a Supabase: " + subidos);

            // GET: lo que quedó en la nube en todo el rango
            int enLaNube = nube.traerRango(usuario, PRIMER_MES.atDay(1), ULTIMO_MES.atEndOfMonth()).size();
            System.out.println("GET del " + PRIMER_MES.atDay(1) + " al " + ULTIMO_MES.atEndOfMonth()
                    + ": " + enLaNube + " movimientos en Supabase.");
        } finally {
            JPAUtil.cerrar();
        }
    }

    private static Usuario buscarOCrearUsuario() {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            List<Usuario> encontrados = em.createQuery(
                            "SELECT u FROM Usuario u WHERE u.correo = :correo", Usuario.class)
                    .setParameter("correo", CORREO)
                    .getResultList();
            if (!encontrados.isEmpty()) {
                // Si ya existía con la clave vieja (demo1234), se le pone la actual para que se pueda entrar.
                Usuario existente = encontrados.get(0);
                UsuarioDAO.actualizarClave(existente.getId(), CLAVE);
                return existente;
            }
        } finally {
            em.close();
        }
        System.out.println("Creando el usuario " + CORREO + " (clave " + CLAVE + ")...");
        return UsuarioDAO.registrar("Usuario Demo", CORREO, CLAVE, PRESUPUESTO);
    }

    private static long contarMovimientos(Integer idUsuario) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            return em.createQuery("SELECT COUNT(m) FROM Movimiento m WHERE m.usuario.id = :u", Long.class)
                    .setParameter("u", idUsuario)
                    .getSingleResult();
        } finally {
            em.close();
        }
    }

    /** Arma los 1000 movimientos: un salario por mes, 2 ingresos extra por mes y el resto gastos. */
    private static List<Movimiento> generar(Usuario usuario) {
        Random azar = new Random(2026);   // semilla fija: siempre salen los mismos datos
        Map<String, Categoria> categorias = new HashMap<>();
        for (Categoria c : MovimientoDAO.listarCategorias()) {
            categorias.put(c.getNombre(), c);
        }

        List<Movimiento> lista = new ArrayList<>();
        for (YearMonth mes = PRIMER_MES; !mes.isAfter(ULTIMO_MES); mes = mes.plusMonths(1)) {
            lista.add(new Movimiento(usuario, categorias.get("Salario"), null, TipoMovimiento.INGRESO,
                    new BigDecimal("12000.00"), mes.atDay(1), "Pago del mes"));
            for (int i = 0; i < 2; i++) {
                String nota = INGRESOS_EXTRA[azar.nextInt(INGRESOS_EXTRA.length)];
                String categoria = nota.startsWith("Trabajo") || nota.startsWith("Clases") ? "Salario" : "Otros";
                lista.add(new Movimiento(usuario, categorias.get(categoria), null, TipoMovimiento.INGRESO,
                        monto(azar, 300, 2500), diaAlAzar(azar, mes), nota));
            }
        }

        int pesoTotal = GASTOS.stream().mapToInt(TipoGasto::peso).sum();
        while (lista.size() < TOTAL) {
            int tiro = azar.nextInt(pesoTotal);
            TipoGasto tipo = GASTOS.get(0);
            for (TipoGasto t : GASTOS) {
                if (tiro < t.peso()) {
                    tipo = t;
                    break;
                }
                tiro -= t.peso();
            }
            YearMonth mes = PRIMER_MES.plusMonths(azar.nextInt(12));
            lista.add(new Movimiento(usuario, categorias.get(tipo.categoria()), null, TipoMovimiento.GASTO,
                    monto(azar, tipo.minimo(), tipo.maximo()), diaAlAzar(azar, mes),
                    tipo.notas()[azar.nextInt(tipo.notas().length)]));
        }

        // en orden de fecha, así los id quedan en el mismo orden que el calendario
        lista.sort(Comparator.comparing(Movimiento::getFecha));
        return lista;
    }

    /** Monto entre mínimo y máximo, redondeado a múltiplos de 5 como se paga en la vida real. */
    private static BigDecimal monto(Random azar, int minimo, int maximo) {
        int valor = minimo + azar.nextInt(maximo - minimo + 1);
        return BigDecimal.valueOf(Math.max(5, Math.round(valor / 5.0) * 5)).setScale(2);
    }

    private static LocalDate diaAlAzar(Random azar, YearMonth mes) {
        return mes.atDay(1 + azar.nextInt(mes.lengthOfMonth()));
    }

    /** Los 1000 en una sola transacción: o entran todos o ninguno. */
    private static void guardarTodos(List<Movimiento> movimientos) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            for (Movimiento m : movimientos) {
                em.persist(m);
            }
            tx.commit();
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }
}
