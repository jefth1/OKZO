package com.pos.core.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteConnection;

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
    private final Path archivo;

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
        this.archivo = archivo.toAbsolutePath();
        this.url = "jdbc:sqlite:" + this.archivo;
    }

    /** Ruta absoluta del archivo de la base. */
    public Path archivo() {
        return archivo;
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
     *
     * <p>La transacción se abre y se confirma a mano ({@code BEGIN IMMEDIATE} … {@code COMMIT}) con la conexión en
     * autocommit. El {@code commit()} de JDBC, en cambio, confirma y en seguida abre <i>otra</i> transacción
     * IMMEDIATE: si otra ventana tomaba el candado justo en medio, fallaba <b>después</b> de guardar, y la pantalla
     * decía «no se registró» de una venta que sí quedó (un reintento la cobraría dos veces). Aquí, una vez hecho el
     * {@code COMMIT}, nada puede convertir lo guardado en un error: ni siquiera un fallo al cerrar la conexión.
     *
     * <p>Las tres sentencias de control van por {@link #control}, no por un {@code Statement}: en autocommit, el
     * driver corre tras cada sentencia un {@code begin}/{@code commit} propio que podría fallar ya confirmado.
     */
    public <T> T enTransaccion(OperacionSQL<T> operacion) {
        if (transaccion.get() != null) {
            return usar(operacion); // ya estamos dentro de una transacción: se reutiliza
        }
        Connection c;
        try {
            c = abrir();
        } catch (SQLException e) {
            throw new DatosException("Error de base de datos", e);
        }
        boolean confirmada = false;
        try {
            control(c, "BEGIN IMMEDIATE"); // toma el candado de escritura (espera hasta 5 s si está ocupado)
            transaccion.set(c);
            T resultado;
            try {
                resultado = operacion.ejecutar(c);
                control(c, "COMMIT"); // si falla, la transacción sigue abierta y se revierte abajo
                confirmada = true;
            } catch (SQLException | RuntimeException e) {
                revertir(c, e);
                throw e;
            } finally {
                transaccion.remove();
            }
            return resultado;
        } catch (SQLException e) {
            throw new DatosException("Error de base de datos", e); // el detalle técnico queda en la causa
        } finally {
            cerrar(c, confirmada);
        }
    }

    /**
     * Ejecuta una sentencia de control de la transacción directamente en SQLite. {@code DB.exec(sql, false)} es la
     * ruta del propio driver para eso: no corre después su {@code begin}/{@code commit} de autocommit
     * ({@code ensureAutoCommit}), que con el {@code COMMIT} ya hecho podría lanzar un error de algo guardado.
     * Revisado en sqlite-jdbc 3.47.1.0 (la versión fijada en el pom).
     */
    private static void control(Connection c, String sql) throws SQLException {
        c.unwrap(SQLiteConnection.class).getDatabase().exec(sql, false);
    }

    /** Deshace lo que haya quedado abierto; un fallo aquí no tapa el error original. */
    private static void revertir(Connection c, Exception original) {
        try {
            if (!c.isClosed()) {
                control(c, "ROLLBACK");
            }
        } catch (SQLException e) {
            original.addSuppressed(e); // p. ej. «no transaction is active» si SQLite ya la deshizo
        }
    }

    /** Cerrar la conexión es lo último: si falla con la transacción ya confirmada, lo guardado sigue valiendo. */
    private static void cerrar(Connection c, boolean confirmada) {
        try {
            c.close();
        } catch (SQLException e) {
            if (confirmada) {
                e.printStackTrace(); // detalle técnico a la consola; la operación sí quedó guardada
            }
            // Sin confirmar, el error que importa es el de la operación (ya se está lanzando)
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

    /** Abre una conexión de escritura (visible para las pruebas, que la envuelven para provocar fallos). */
    Connection abrir() throws SQLException {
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
