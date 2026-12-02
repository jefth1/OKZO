package com.pos.core.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.sqlite.SQLiteConfig;

/**
 * Punto único de acceso a la base de datos SQLite.
 *
 * <p>Los DAO nunca abren ni cierran conexiones: piden una operación con {@link #usar} y esta
 * clase decide qué conexión usar. Si hay una transacción en curso en el hilo actual
 * (abierta con {@link #enTransaccion}), todas las operaciones la comparten; así varios DAO
 * pueden escribir de forma atómica sin conocerse entre sí.
 */
public class ConexionBD {

    /** Conexión de la transacción activa en este hilo (null si no hay transacción). */
    private final ThreadLocal<Connection> transaccion = new ThreadLocal<>();
    private final String url;

    /**
     * @param archivo ruta del archivo .db; sus carpetas se crean si no existen
     */
    public ConexionBD(Path archivo) {
        try {
            Path carpeta = archivo.toAbsolutePath().getParent();
            if (carpeta != null) {
                Files.createDirectories(carpeta);
            }
        } catch (IOException e) {
            throw new DatosException("No se pudo crear la carpeta de datos: " + archivo, e);
        }
        this.url = "jdbc:sqlite:" + archivo.toAbsolutePath();
    }

    /**
     * Ubicación del archivo de datos: {@code ~/.okzo/okzo.db}.
     * Se puede cambiar con {@code -Dokzo.db=/otra/ruta.db} (útil para pruebas).
     */
    public static Path rutaPredeterminada() {
        String personalizada = System.getProperty("okzo.db");
        return personalizada != null
                ? Path.of(personalizada)
                : Path.of(System.getProperty("user.home"), ".okzo", "okzo.db");
    }

    /** Ejecuta una operación con la transacción actual o, si no hay, con una conexión nueva. */
    public <T> T usar(OperacionSQL<T> operacion) {
        Connection actual = transaccion.get();
        try {
            if (actual != null) {
                return operacion.ejecutar(actual);
            }
            try (Connection c = abrir()) {
                return operacion.ejecutar(c);
            }
        } catch (SQLException e) {
            throw new DatosException("Error de base de datos", e); // el detalle técnico queda en la causa
        }
    }

    /** true si este hilo está dentro de {@link #enTransaccion}. */
    public boolean enTransaccionActiva() {
        return transaccion.get() != null;
    }

    /**
     * Ejecuta la operación dentro de una transacción: si algo falla (incluida una
     * validación de negocio), se revierte todo y nada queda a medias.
     */
    public <T> T enTransaccion(OperacionSQL<T> operacion) {
        if (transaccion.get() != null) {
            return usar(operacion); // ya estamos dentro de una transacción: se reutiliza
        }
        try (Connection c = abrir()) {
            c.setAutoCommit(false);
            transaccion.set(c);
            try {
                T resultado = operacion.ejecutar(c);
                c.commit();
                return resultado;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                transaccion.remove();
            }
        } catch (SQLException e) {
            throw new DatosException("Error de base de datos", e); // el detalle técnico queda en la causa
        }
    }

    /**
     * Transacción de solo lectura (reportes): ve una foto coherente de los datos (todo lo leído es del mismo
     * momento) pero <b>no</b> toma el candado de escritura, así Caja puede cobrar mientras el jefe consulta.
     * Con el diario WAL, los lectores y el que escribe no se esperan entre sí.
     */
    public <T> T enLectura(OperacionSQL<T> operacion) {
        if (transaccion.get() != null) {
            return usar(operacion);
        }
        try (Connection c = DriverManager.getConnection(url, LECTURA.toProperties())) {
            c.setAutoCommit(false);
            transaccion.set(c);
            try {
                return operacion.ejecutar(c);
            } finally {
                transaccion.remove();
                try {
                    c.rollback(); // no escribió nada: solo suelta la foto
                } catch (SQLException ignorada) {
                    // Un fallo al soltar la foto no debe tapar el error (o el resultado) de la operación
                }
            }
        } catch (SQLException e) {
            throw new DatosException("Error de base de datos", e);
        }
    }

    private Connection abrir() throws SQLException {
        return DriverManager.getConnection(url, CONFIGURACION.toProperties());
    }

    /**
     * Configuración de cada conexión:
     * <ul>
     *   <li>Llaves foráneas activas (SQLite las ignora si no se piden).</li>
     *   <li>Transacciones IMMEDIATE: toman el candado de escritura al empezar, así dos ventanas
     *       abiertas por error no pueden validar y escribir a la vez (p. ej. registrar dos jefes).</li>
     *   <li>Si la base está ocupada, espera hasta 5 s en lugar de fallar de inmediato.</li>
     *   <li>Diario WAL: leer (reportes) no frena a quien escribe (Caja) ni al revés.</li>
     * </ul>
     */
    private static final SQLiteConfig CONFIGURACION = crearConfiguracion(SQLiteConfig.TransactionMode.IMMEDIATE);
    /** Para {@link #enLectura}: DEFERRED, no pide el candado de escritura. */
    private static final SQLiteConfig LECTURA = crearConfiguracion(SQLiteConfig.TransactionMode.DEFERRED);

    private static SQLiteConfig crearConfiguracion(SQLiteConfig.TransactionMode modo) {
        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);
        config.setTransactionMode(modo);
        config.setJournalMode(SQLiteConfig.JournalMode.WAL);
        config.setBusyTimeout(5000);
        return config;
    }

    /** Operación sobre una conexión JDBC que puede lanzar {@link SQLException}. */
    @FunctionalInterface
    public interface OperacionSQL<T> {
        T ejecutar(Connection conexion) throws SQLException;
    }
}
