package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.AjustesTicket;
import com.pos.core.model.AjustesTicket.Papel;
import com.pos.core.model.LogoTicket;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;

/** Implementación SQLite de {@link TiendaDAO}. La tienda es siempre la fila con id = 1. */
public class TiendaDAOSQLite implements TiendaDAO {

    private final ConexionBD bd;

    public TiendaDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public Optional<String> obtenerNombre() {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT nombre FROM tienda WHERE id = 1");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getString(1)) : Optional.empty();
            }
        });
    }

    @Override
    public boolean revisarPermisos() {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT revisar_permisos FROM tienda WHERE id = 1");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            }
        });
    }

    @Override
    public void permisosRevisados() {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE tienda SET revisar_permisos = 0 WHERE id = 1")) {
                return ps.executeUpdate();
            }
        });
    }

    @Override
    public AjustesTicket ajustesTicket() {
        return bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT impresora, papel, automatico, abre_cajon, sin_acentos, "
                    + "logo, con_nombre, encabezado, pie FROM ajustes_ticket WHERE id = 1");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
                byte[] logo = rs.getBytes(6);
                return new AjustesTicket(rs.getString(1), Papel.valueOf(rs.getString(2)), rs.getBoolean(3),
                        rs.getBoolean(4), rs.getBoolean(5), logo == null ? null : new LogoTicket(logo), rs.getBoolean(7),
                        rs.getString(8), rs.getString(9));
            }
        });
    }

    @Override
    public void guardarAjustesTicket(AjustesTicket a) {
        bd.usar(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE ajustes_ticket SET impresora = ?, papel = ?, "
                    + "automatico = ?, abre_cajon = ?, sin_acentos = ?, logo = ?, con_nombre = ?, encabezado = ?, pie = ? WHERE id = 1")) {
                ps.setString(1, a.impresora());
                ps.setString(2, a.papel().name());
                ps.setInt(3, a.automatico() ? 1 : 0);
                ps.setInt(4, a.abreCajon() ? 1 : 0);
                ps.setInt(5, a.sinAcentos() ? 1 : 0);
                ps.setBytes(6, a.logo() == null ? null : a.logo().png());
                ps.setInt(7, a.conNombre() ? 1 : 0);
                ps.setString(8, a.encabezado());
                ps.setString(9, a.pie());
                return ps.executeUpdate();
            }
        });
    }

    @Override
    public void guardarNombre(String nombre) {
        bd.usar(c -> {
            String sql = "INSERT INTO tienda (id, nombre) VALUES (1, ?) "
                    + "ON CONFLICT (id) DO UPDATE SET nombre = excluded.nombre";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, nombre);
                return ps.executeUpdate();
            }
        });
    }
}
