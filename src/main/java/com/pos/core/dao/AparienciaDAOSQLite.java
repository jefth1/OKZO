package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.tema.Apariencia;
import com.pos.core.tema.Estacion;
import com.pos.core.tema.Opciones.Densidad;
import com.pos.core.tema.Opciones.ModoColor;
import com.pos.core.tema.Opciones.ModoPantalla;
import com.pos.core.tema.Opciones.Navegacion;
import com.pos.core.tema.Opciones.TamanoLetra;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;

/** Implementación SQLite de {@link AparienciaDAO}. Las opciones se guardan por su nombre de enum. */
public class AparienciaDAOSQLite implements AparienciaDAO {

    private final ConexionBD bd;

    public AparienciaDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public Optional<Apariencia> buscar(int usuarioId) {
        return bd.usar(c -> {
            String sql = "SELECT estacion, modo, tamano_letra, densidad, navegacion, pantalla "
                    + "FROM apariencia_usuario WHERE usuario_id = ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, usuarioId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    Apariencia base = Apariencia.PREDETERMINADA;
                    return Optional.of(new Apariencia(
                            leer(Estacion.class, rs.getString("estacion"), base.estacion()),
                            leer(ModoColor.class, rs.getString("modo"), base.modo()),
                            leer(TamanoLetra.class, rs.getString("tamano_letra"), base.letra()),
                            leer(Densidad.class, rs.getString("densidad"), base.densidad()),
                            leer(Navegacion.class, rs.getString("navegacion"), base.navegacion()),
                            leer(ModoPantalla.class, rs.getString("pantalla"), base.pantalla())));
                }
            }
        });
    }

    /**
     * Convierte el texto guardado en su opción. Si una versión futura renombra una opción,
     * se usa la predeterminada en lugar de impedir que el usuario entre.
     */
    private static <E extends Enum<E>> E leer(Class<E> tipo, String texto, E siFalla) {
        try {
            return texto == null ? siFalla : Enum.valueOf(tipo, texto);
        } catch (IllegalArgumentException desconocido) {
            return siFalla;
        }
    }

    @Override
    public void guardar(int usuarioId, Apariencia a) {
        bd.usar(c -> {
            // "Upsert": inserta la primera vez y actualiza las siguientes
            String sql = "INSERT INTO apariencia_usuario "
                    + "(usuario_id, estacion, modo, tamano_letra, densidad, navegacion, pantalla) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?) "
                    + "ON CONFLICT (usuario_id) DO UPDATE SET estacion = excluded.estacion, "
                    + "modo = excluded.modo, tamano_letra = excluded.tamano_letra, "
                    + "densidad = excluded.densidad, navegacion = excluded.navegacion, "
                    + "pantalla = excluded.pantalla";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, usuarioId);
                ps.setString(2, a.estacion().name());
                ps.setString(3, a.modo().name());
                ps.setString(4, a.letra().name());
                ps.setString(5, a.densidad().name());
                ps.setString(6, a.navegacion().name());
                ps.setString(7, a.pantalla().name());
                return ps.executeUpdate();
            }
        });
    }

    @Override
    public boolean desglosado(int usuarioId, String clave) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT 1 FROM desgloses_usuario WHERE usuario_id = ? AND clave = ?")) {
                ps.setInt(1, usuarioId);
                ps.setString(2, clave);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    @Override
    public void desglosar(int usuarioId, String clave, boolean abierto) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(abierto
                    ? "INSERT OR IGNORE INTO desgloses_usuario (usuario_id, clave) VALUES (?, ?)"
                    : "DELETE FROM desgloses_usuario WHERE usuario_id = ? AND clave = ?")) {
                ps.setInt(1, usuarioId);
                ps.setString(2, clave);
                return ps.executeUpdate();
            }
        });
    }
}
