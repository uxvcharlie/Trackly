package com.example.trackly.dao;

import com.example.trackly.database.JPAUtil;
import com.example.trackly.model.Categoria;
import com.example.trackly.model.Clase;
import com.example.trackly.model.Movimiento;
import com.example.trackly.model.TipoMovimiento;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public class MovimientoDAO {

    /**
     * Filtros de Finanzas. Todos son opcionales (null = sin ese filtro).
     * desde/hasta van incluidas; montoMin/montoMax también.
     */
    public record Filtro(LocalDate desde, LocalDate hasta, Integer idCategoria, TipoMovimiento tipo,
                         BigDecimal montoMin, BigDecimal montoMax) {

        public static Filtro delMes(YearMonth mes) {
            return new Filtro(mes.atDay(1), mes.atEndOfMonth(), null, null, null, null);
        }
    }

    /** Totales de lo filtrado (de todas las páginas, no solo de la que se ve). */
    public record Resumen(long cantidad, BigDecimal ingresos, BigDecimal gastos) {
        public BigDecimal balance() {
            return ingresos.subtract(gastos);
        }
    }

    // Arma el WHERE con solo los filtros que vienen, igual para listar y para los totales
    private static String where(Filtro f) {
        StringBuilder w = new StringBuilder(" WHERE m.usuario.id = :idUsuario");
        if (f.desde() != null) w.append(" AND m.fecha >= :desde");
        if (f.hasta() != null) w.append(" AND m.fecha <= :hasta");
        if (f.idCategoria() != null) w.append(" AND m.categoria.id = :idCategoria");
        if (f.tipo() != null) w.append(" AND m.tipo = :tipo");
        if (f.montoMin() != null) w.append(" AND m.monto >= :min");
        if (f.montoMax() != null) w.append(" AND m.monto <= :max");
        return w.toString();
    }

    private static void parametros(Query q, Integer idUsuario, Filtro f) {
        q.setParameter("idUsuario", idUsuario);
        if (f.desde() != null) q.setParameter("desde", f.desde());
        if (f.hasta() != null) q.setParameter("hasta", f.hasta());
        if (f.idCategoria() != null) q.setParameter("idCategoria", f.idCategoria());
        if (f.tipo() != null) q.setParameter("tipo", f.tipo());
        if (f.montoMin() != null) q.setParameter("min", f.montoMin());
        if (f.montoMax() != null) q.setParameter("max", f.montoMax());
    }

    /**
     * Una página de movimientos con los filtros. primero = desde qué fila (0, 100, 200...),
     * cantidad = cuántas. Con miles de registros la tabla solo carga lo que se ve.
     */
    public static List<Movimiento> listar(Integer idUsuario, Filtro f, int primero, int cantidad) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            TypedQuery<Movimiento> q = em.createQuery(
                    "SELECT m FROM Movimiento m JOIN FETCH m.categoria LEFT JOIN FETCH m.clase"
                            + where(f) + " ORDER BY m.fecha DESC, m.id DESC", Movimiento.class);
            parametros(q, idUsuario, f);
            q.setFirstResult(primero);
            q.setMaxResults(cantidad);
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    /** Todos los movimientos que cumplen el filtro (lo usa el respaldo, que manda por lotes). */
    public static List<Movimiento> listarTodos(Integer idUsuario, Filtro f) {
        return listar(idUsuario, f, 0, Integer.MAX_VALUE);
    }

    /** Lo de antes: un mes y una categoría. */
    public static List<Movimiento> listar(Integer idUsuario, YearMonth mes, Integer idCategoria) {
        Filtro f = mes == null ? new Filtro(null, null, idCategoria, null, null, null)
                : new Filtro(mes.atDay(1), mes.atEndOfMonth(), idCategoria, null, null, null);
        return listarTodos(idUsuario, f);
    }

    /** Cantidad, ingresos y gastos de todo lo filtrado: lo suma la base, sin traer las filas. */
    public static Resumen resumen(Integer idUsuario, Filtro f) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            TypedQuery<Object[]> q = em.createQuery(
                    "SELECT COUNT(m), "
                            + "SUM(CASE WHEN m.tipo = :ingreso THEN m.monto ELSE 0 END), "
                            + "SUM(CASE WHEN m.tipo = :gasto THEN m.monto ELSE 0 END) "
                            + "FROM Movimiento m" + where(f), Object[].class);
            parametros(q, idUsuario, f);
            q.setParameter("ingreso", TipoMovimiento.INGRESO);
            q.setParameter("gasto", TipoMovimiento.GASTO);
            Object[] fila = q.getSingleResult();
            return new Resumen((Long) fila[0], aDecimal(fila[1]), aDecimal(fila[2]));
        } finally {
            em.close();
        }
    }

    private static BigDecimal aDecimal(Object valor) {
        if (valor == null) return BigDecimal.ZERO;
        return valor instanceof BigDecimal b ? b : new BigDecimal(valor.toString());
    }

    public static void guardar(Movimiento movimiento) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(movimiento);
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

    public static int actualizar(Integer id, Integer idUsuario, Categoria categoria, Clase clase,
                                 TipoMovimiento tipo, BigDecimal monto, LocalDate fecha, String nota) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            int filas = em.createQuery(
                            "UPDATE Movimiento m SET m.categoria = :categoria, m.clase = :clase, " +
                                    "m.tipo = :tipo, m.monto = :monto, m.fecha = :fecha, m.nota = :nota " +
                                    "WHERE m.id = :id AND m.usuario.id = :idUsuario")
                    .setParameter("categoria", categoria)
                    .setParameter("clase", clase)
                    .setParameter("tipo", tipo)
                    .setParameter("monto", monto)
                    .setParameter("fecha", fecha)
                    .setParameter("nota", nota)
                    .setParameter("id", id)
                    .setParameter("idUsuario", idUsuario)
                    .executeUpdate();
            tx.commit();
            return filas;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    public static int borrar(Integer id, Integer idUsuario) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            int filas = em.createQuery(
                            "DELETE FROM Movimiento m WHERE m.id = :id AND m.usuario.id = :idUsuario")
                    .setParameter("id", id)
                    .setParameter("idUsuario", idUsuario)
                    .executeUpdate();
            tx.commit();
            return filas;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    public static List<Categoria> listarCategorias() {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            return em.createQuery("SELECT c FROM Categoria c ORDER BY c.nombre", Categoria.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public static List<Clase> listarClases(Integer idUsuario) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            return em.createQuery(
                            "SELECT c FROM Clase c WHERE c.usuario.id = :idUsuario " +
                                    "ORDER BY c.dia, c.horaInicio", Clase.class)
                    .setParameter("idUsuario", idUsuario)
                    .getResultList();
        } finally {
            em.close();
        }
    }
}