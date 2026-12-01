package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Evento;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** Implementación SQLite de {@link BitacoraDAO}. */
public class BitacoraDAOSQLite implements BitacoraDAO {

    private final ConexionBD bd;

    public BitacoraDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public void registrar(Integer usuarioId, Evento evento, String detalle) {
        bd.usar(c -> {
            String sql = "INSERT INTO bitacora (usuario_id, evento, detalle) VALUES (?, ?, ?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                if (usuarioId == null) {
                    ps.setNull(1, Types.INTEGER);
                } else {
                    ps.setInt(1, usuarioId);
                }
                ps.setString(2, evento.name());
                ps.setString(3, detalle == null ? "" : detalle);
                return ps.executeUpdate();
            }
        });
    }

    @Override
    public List<Registro> ultimos(int limite) {
        return bd.usar(c -> {
            String sql = "SELECT id, fecha, usuario_id, evento, detalle FROM bitacora ORDER BY id DESC LIMIT ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, limite);
                try (ResultSet rs = ps.executeQuery()) {
                    List<Registro> lista = new ArrayList<>();
                    while (rs.next()) {
                        // wasNull() solo vale para la ÚLTIMA columna leída: se consulta justo después
                        int usuario = rs.getInt("usuario_id");
                        Integer usuarioId = rs.wasNull() ? null : usuario;
                        lista.add(new Registro(rs.getLong("id"), rs.getString("fecha"), usuarioId,
                                Evento.valueOf(rs.getString("evento")), rs.getString("detalle")));
                    }
                    return lista;
                }
            }
        });
    }
}
