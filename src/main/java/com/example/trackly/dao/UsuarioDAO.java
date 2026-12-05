package com.example.trackly.dao;

import com.example.trackly.database.JPAUtil;
import com.example.trackly.model.Usuario;
import com.example.trackly.servicio.ValidadorClave;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.mindrot.jbcrypt.BCrypt;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public class UsuarioDAO {

    private static final int COSTO_BCRYPT = 12;

    public static Usuario registrar(String nombre, String correo, String clave, BigDecimal presupuesto) {
        exigirClaveValida(clave);
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            String hash = BCrypt.hashpw(clave, BCrypt.gensalt(COSTO_BCRYPT));   // la clave nunca se guarda tal cual
            Usuario u = new Usuario(nombre, correo.trim().toLowerCase(), hash, presupuesto);
            em.persist(u);
            tx.commit();
            return u;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    /** Actualiza el hash de la clave del usuario tras validar la política de seguridad. */
    public static int actualizarClave(Integer idUsuario, String nuevaClave) {
        exigirClaveValida(nuevaClave);
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            String hash = BCrypt.hashpw(nuevaClave, BCrypt.gensalt(COSTO_BCRYPT));
            int filas = em.createQuery("UPDATE Usuario u SET u.hashClave = :hash WHERE u.id = :id")
                    .setParameter("hash", hash)
                    .setParameter("id", idUsuario)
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

    private static void exigirClaveValida(String clave) {
        Optional<String> error = ValidadorClave.mensajeError(clave);
        if (error.isPresent()) {
            throw new IllegalArgumentException(error.get());
        }
    }

    public static Usuario login(String correo, String clave) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            List<Usuario> encontrados = em.createQuery(
                            "SELECT u FROM Usuario u WHERE u.correo = :correo", Usuario.class)
                    .setParameter("correo", correo.trim().toLowerCase())
                    .getResultList();
            if (encontrados.isEmpty()) {
                return null;
            }
            Usuario u = encontrados.get(0);
            return BCrypt.checkpw(clave, u.getHashClave()) ? u : null;
        } finally {
            em.close();
        }
    }

    /** Cambia el presupuesto del mes del usuario. Devuelve cuántas filas cambió (1 si salió bien). */
    public static int actualizarPresupuesto(Integer idUsuario, BigDecimal presupuesto) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            int filas = em.createQuery("UPDATE Usuario u SET u.presupuestoMes = :presupuesto WHERE u.id = :id")
                    .setParameter("presupuesto", presupuesto)
                    .setParameter("id", idUsuario)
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
}
