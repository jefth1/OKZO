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
}
