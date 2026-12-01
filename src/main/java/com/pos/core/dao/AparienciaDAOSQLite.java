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
                    return Optional.of(new Apariencia(
                            Estacion.valueOf(rs.getString("estacion")),
                            ModoColor.valueOf(rs.getString("modo")),
                            TamanoLetra.valueOf(rs.getString("tamano_letra")),
                            Densidad.valueOf(rs.getString("densidad")),
                            Navegacion.valueOf(rs.getString("navegacion")),
                            ModoPantalla.valueOf(rs.getString("pantalla"))));
                }
            }
        });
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
}
