package com.pos.core.db;

/**
 * Error al leer o escribir en la base de datos.
 *
 * <p>Envuelve a {@link java.sql.SQLException} (que es verificada) para que las capas
 * superiores no dependan de JDBC. Así, cambiar SQLite por un servidor no toca los servicios.
 */
public class DatosException extends RuntimeException {

    public DatosException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
