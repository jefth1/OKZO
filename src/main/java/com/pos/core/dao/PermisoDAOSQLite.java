package com.pos.core.dao;

import com.pos.core.db.ConexionBD;
import com.pos.core.model.Permiso;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Implementación SQLite de {@link PermisoDAO} (tabla {@code permisos_usuario}, V11). */
public class PermisoDAOSQLite implements PermisoDAO {

    private final ConexionBD bd;

    public PermisoDAOSQLite(ConexionBD bd) {
        this.bd = bd;
    }

    @Override
    public Set<Permiso> de(int usuarioId) {
        return bd.usar(c -> {
            Set<Permiso> s = EnumSet.noneOf(Permiso.class);
            try (PreparedStatement ps = c.prepareStatement("SELECT permiso FROM permisos_usuario WHERE usuario_id = ?")) {
                ps.setInt(1, usuarioId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        agregar(s, rs.getString(1));
                    }
                }
            }
            return s;
        });
    }

    @Override
    public Map<Integer, Set<Permiso>> deTodos() {
        return bd.usar(c -> {
            Map<Integer, Set<Permiso>> m = new HashMap<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT usuario_id, permiso FROM permisos_usuario");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    agregar(m.computeIfAbsent(rs.getInt(1), k -> EnumSet.noneOf(Permiso.class)), rs.getString(2));
                }
            }
            return m;
        });
    }

    @Override
    public void guardar(int usuarioId, Set<Permiso> permisos) {
        // Borrar e insertar en la transacción de quien llama (el servicio): nunca queda a medias. Solo se borran los
        // permisos que esta versión conoce: uno de una versión más nueva (que aquí no se muestra) se conserva
        bd.usar(c -> {
            String conocidos = String.join(", ", java.util.Collections.nCopies(Permiso.values().length, "?"));
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM permisos_usuario WHERE usuario_id = ? AND permiso IN (" + conocidos + ")")) {
                ps.setInt(1, usuarioId);
                for (Permiso p : Permiso.values()) {
                    ps.setString(p.ordinal() + 2, p.name());
                }
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO permisos_usuario (usuario_id, permiso) VALUES (?, ?)")) {
                for (Permiso p : permisos) {
                    ps.setInt(1, usuarioId);
                    ps.setString(2, p.name());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
    }

    /** Un permiso de una versión más nueva (que esta no conoce) no impide leer los demás. */
    private static void agregar(Set<Permiso> s, String nombre) {
        try {
            s.add(Permiso.valueOf(nombre));
        } catch (IllegalArgumentException | NullPointerException desconocido) {
            // se ignora
        }
    }
}
