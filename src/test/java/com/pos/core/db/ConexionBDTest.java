package com.pos.core.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Transacciones de {@link ConexionBD}: lo confirmado nunca se reporta como fallido. */
class ConexionBDTest {

    @TempDir
    Path carpeta;

    /** Llamadas al {@code commit()} de JDBC, que confirma y abre otra transacción (lo que ya no se usa). */
    private final AtomicInteger commitsJdbc = new AtomicInteger();
    /** SQL ejecutado con un {@code Statement} (en autocommit, el driver le agrega su propio begin/commit). */
    private final List<String> porStatement = new CopyOnWriteArrayList<>();
    private boolean fallarAlCerrar;
    private ConexionBD bd;

    @BeforeEach
    void preparar() {
        bd = new ConexionBD(carpeta.resolve("prueba.db")) {
            @Override
            Connection abrir() throws SQLException {
                Connection real = super.abrir();
                // La conexión real, envuelta: cuenta commit() y puede fallar al cerrarse
                return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                        new Class<?>[] {Connection.class}, (proxy, metodo, args) -> {
                            if (metodo.getName().equals("commit")) {
                                commitsJdbc.incrementAndGet();
                            }
                            if (metodo.getName().equals("createStatement")) {
                                Statement st = (Statement) metodo.invoke(real, args);
                                return Proxy.newProxyInstance(Statement.class.getClassLoader(),
                                        new Class<?>[] {Statement.class}, (p2, m2, a2) -> {
                                            if (m2.getName().startsWith("execute") && a2 != null
                                                    && a2[0] instanceof String sql) {
                                                porStatement.add(sql.trim().toUpperCase());
                                            }
                                            try {
                                                return m2.invoke(st, a2);
                                            } catch (InvocationTargetException e) {
                                                throw e.getCause();
                                            }
                                        });
                            }
                            if (metodo.getName().equals("close") && fallarAlCerrar) {
                                real.close();
                                throw new SQLException("fallo de prueba al cerrar");
                            }
                            try {
                                return metodo.invoke(real, args);
                            } catch (InvocationTargetException e) {
                                throw e.getCause();
                            }
                        });
            }
        };
        bd.usar(c -> c.createStatement().executeUpdate("CREATE TABLE t (n INTEGER)"));
    }

    private int filas() {
        return bd.usar(c -> {
            try (ResultSet rs = c.createStatement().executeQuery("SELECT COUNT(*) FROM t")) {
                rs.next();
                return rs.getInt(1);
            }
        });
    }

    @Test
    void confirmaUnaSolaVezSinAbrirOtraTransaccion() {
        assertEquals("hecho", bd.enTransaccion(c -> {
            c.createStatement().executeUpdate("INSERT INTO t VALUES (1)");
            return "hecho";
        }));
        assertEquals(1, filas());
        assertEquals(0, commitsJdbc.get(), "COMMIT a mano: el commit() de JDBC abriría otra transacción IMMEDIATE");
        // El control de la transacción no pasa por un Statement (que en autocommit agrega su begin/commit)
        assertTrue(porStatement.stream().noneMatch(sql -> sql.startsWith("BEGIN") || sql.startsWith("COMMIT")
                || sql.startsWith("ROLLBACK")), porStatement.toString());
        assertTrue(porStatement.contains("INSERT INTO T VALUES (1)"), "El proxy sí ve las sentencias de la operación");
    }

    @Test
    void unFalloAlCerrarDespuesDeConfirmarNoConvierteLoGuardadoEnError() {
        fallarAlCerrar = true;
        // Lo guardado se devuelve: la pantalla no dirá «no se registró» de algo que sí quedó
        assertEquals("cobrada", bd.enTransaccion(c -> {
            c.createStatement().executeUpdate("INSERT INTO t VALUES (1)");
            return "cobrada";
        }));
        fallarAlCerrar = false;
        assertEquals(1, filas());
    }

    @Test
    void unLoteDentroDeLaTransaccionSeRevierteCompletoSiAlgoFallaDespues() {
        // Los DAO usan executeBatch dentro de enTransaccion: el driver intenta su propio «begin;» al terminar el lote
        // y debe ignorarlo (ya hay transacción). Si una versión nueva del driver confirmara ahí, esto lo detecta.
        assertThrows(IllegalStateException.class, () -> bd.enTransaccion(c -> {
            try (var ps = c.prepareStatement("INSERT INTO t VALUES (?)")) {
                for (int i = 0; i < 3; i++) {
                    ps.setInt(1, i);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            c.createStatement().executeUpdate("INSERT INTO t VALUES (9)");
            throw new IllegalStateException("validación de prueba después del lote");
        }));
        assertEquals(0, filas(), "Ni el lote ni lo de después quedaron guardados");
    }

    @Test
    void siLaOperacionFallaNadaQuedaGuardadoYSePuedeVolverAEscribir() {
        assertThrows(IllegalStateException.class, () -> bd.enTransaccion(c -> {
            c.createStatement().executeUpdate("INSERT INTO t VALUES (1)");
            throw new IllegalStateException("validación de prueba");
        }));
        assertEquals(0, filas());
        // El candado se soltó: otra transacción escribe sin esperar
        bd.enTransaccion(c -> c.createStatement().executeUpdate("INSERT INTO t VALUES (2)"));
        assertEquals(1, filas());
    }
}
