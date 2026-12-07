package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Evento;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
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
        registrar(usuarioId, null, evento, detalle);
    }

    @Override
    public void registrar(Integer usuarioId, Integer autorizoId, Evento evento, String detalle) {
        bd.usar(c -> {
            String sql = "INSERT INTO bitacora (usuario_id, autorizo_id, evento, detalle) VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ponerEnteroONulo(ps, 1, usuarioId);
                ponerEnteroONulo(ps, 2, autorizoId);
                ps.setString(3, evento.name());
                ps.setString(4, detalle == null ? "" : detalle);
                return ps.executeUpdate();
            }
        });
    }

    private static void ponerEnteroONulo(PreparedStatement ps, int indice, Integer valor) throws SQLException {
        if (valor == null) {
            ps.setNull(indice, Types.INTEGER);
        } else {
            ps.setInt(indice, valor);
        }
    }

    /** wasNull() solo vale para la ÚLTIMA columna leída: se consulta justo después de cada getInt. */
    private static Integer enteroONulo(ResultSet rs, String columna) throws SQLException {
        int valor = rs.getInt(columna);
        return rs.wasNull() ? null : valor;
    }

    @Override
    public java.util.Optional<Registro> ultimo(Evento evento) {
        return bd.usar(c -> {
            String sql = "SELECT id, fecha, usuario_id, autorizo_id, evento, detalle FROM bitacora WHERE evento = ? "
                    + "ORDER BY id DESC LIMIT 1";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, evento.name());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return java.util.Optional.empty();
                    }
                    return java.util.Optional.of(new Registro(rs.getLong("id"), rs.getString("fecha"),
                            enteroONulo(rs, "usuario_id"), enteroONulo(rs, "autorizo_id"), evento,
                            rs.getString("detalle")));
                }
            }
        });
    }

    @Override
    public List<Registro> desde(Evento evento, long despuesDe) {
        return bd.usar(c -> {
            String sql = "SELECT id, fecha, usuario_id, autorizo_id, evento, detalle FROM bitacora WHERE evento = ? "
                    + "AND id > ? ORDER BY id";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, evento.name());
                ps.setLong(2, despuesDe);
                try (ResultSet rs = ps.executeQuery()) {
                    List<Registro> lista = new ArrayList<>();
                    while (rs.next()) {
                        lista.add(new Registro(rs.getLong("id"), rs.getString("fecha"),
                                enteroONulo(rs, "usuario_id"), enteroONulo(rs, "autorizo_id"), evento,
                                rs.getString("detalle")));
                    }
                    return lista;
                }
            }
        });
    }

    @Override
    public List<Registro> ultimos(int limite) {
        return bd.usar(c -> {
            String sql = "SELECT id, fecha, usuario_id, autorizo_id, evento, detalle FROM bitacora ORDER BY id DESC LIMIT ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, limite);
                try (ResultSet rs = ps.executeQuery()) {
                    List<Registro> lista = new ArrayList<>();
                    while (rs.next()) {
                        lista.add(new Registro(rs.getLong("id"), rs.getString("fecha"),
                                enteroONulo(rs, "usuario_id"), enteroONulo(rs, "autorizo_id"),
                                Evento.valueOf(rs.getString("evento")), rs.getString("detalle")));
                    }
                    return lista;
                }
            }
        });
    }
}
