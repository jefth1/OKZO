package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

/** Implementación SQLite de {@link ReglaAlcoholDAO}. */
public class ReglaAlcoholDAOSQLite implements ReglaAlcoholDAO {

    private final ConexionBD bd;

    public ReglaAlcoholDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public Horario horario() {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT hora_inicio, hora_fin FROM regla_alcohol WHERE id = 1");
                 ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    // La migración V3 siempre crea la fila; sin ella, lo seguro es no permitir
                    return new Horario(LocalTime.MIDNIGHT, LocalTime.MIDNIGHT);
                }
                return new Horario(LocalTime.parse(rs.getString(1)), LocalTime.parse(rs.getString(2)));
            }
        });
    }

    @Override
    public boolean horarioConfirmado() {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT confirmada FROM regla_alcohol WHERE id = 1");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1; // sin fila, lo seguro es no permitir
            }
        });
    }

    @Override
    public Optional<String> leySeca(LocalDate fecha) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT motivo FROM dias_ley_seca WHERE fecha = ?")) {
                ps.setString(1, fecha.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(rs.getString(1)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public void guardarHorario(Horario horario) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO regla_alcohol (id, hora_inicio, hora_fin, confirmada) VALUES (1, ?, ?, 1) "
                            + "ON CONFLICT (id) DO UPDATE SET hora_inicio = excluded.hora_inicio, "
                            + "hora_fin = excluded.hora_fin, confirmada = 1")) {
                ps.setString(1, horario.inicio().toString());
                ps.setString(2, horario.fin().toString());
                return ps.executeUpdate();
            }
        });
    }

    @Override
    public java.util.List<DiaLeySeca> diasLeySeca(LocalDate desde) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT fecha, motivo, revision FROM dias_ley_seca WHERE fecha >= ? ORDER BY fecha")) {
                ps.setString(1, desde.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    java.util.List<DiaLeySeca> dias = new java.util.ArrayList<>();
                    while (rs.next()) {
                        dias.add(new DiaLeySeca(LocalDate.parse(rs.getString(1)), rs.getString(2), rs.getString(3)));
                    }
                    return dias;
                }
            }
        });
    }

    @Override
    public void guardarLeySeca(LocalDate fecha, String motivo) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO dias_ley_seca (fecha, motivo, revision) VALUES (?, ?, lower(hex(randomblob(8)))) "
                            + "ON CONFLICT (fecha) DO UPDATE SET motivo = excluded.motivo, revision = excluded.revision")) {
                ps.setString(1, fecha.toString());
                ps.setString(2, motivo);
                return ps.executeUpdate();
            }
        });
    }

    @Override
    public boolean quitarLeySeca(LocalDate fecha) {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM dias_ley_seca WHERE fecha = ?")) {
                ps.setString(1, fecha.toString());
                return ps.executeUpdate() == 1;
            }
        });
    }
}
