package com.pos.core.db;

import java.nio.file.Path;

/** Para pruebas de otros paquetes: crea una base como la deja la 1.0.0 (esquema V8, diario WAL). */
public final class BaseAntigua {

    private BaseAntigua() {
    }

    /** Base con el esquema hasta {@code version} (sin datos): para probar lo que pasa antes de migrar. */
    public static ConexionBD enVersion(Path archivo, int version) {
        ConexionBD bd = new ConexionBD(archivo);
        Migraciones.aplicarHasta(bd, version);
        return bd;
    }

    /**
     * @param conTienda true: con la tienda «Abarrotes Lupita» y un jefe registrados (tienda configurada)
     */
    public static ConexionBD crear(Path archivo, boolean conTienda) {
        ConexionBD bd = new ConexionBD(archivo);
        Migraciones.aplicarHasta(bd, 8);
        if (conTienda) {
            bd.usar(c -> {
                var s = c.createStatement();
                s.executeUpdate("INSERT INTO tienda (id, nombre) VALUES (1, 'Abarrotes Lupita')");
                s.executeUpdate("INSERT INTO usuarios (nombre, rol, hash_secreto) VALUES ('Don Beto', 'ADMINISTRADOR', 'x')");
                return null;
            });
        }
        return bd;
    }
}
