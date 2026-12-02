package com.pos.core.service;

import com.pos.core.dao.DirectorioDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Contacto;
import java.util.List;
import java.util.regex.Pattern;

/** Directorio de proveedores o de clientes que administra el jefe: alta, edición, activar y desactivar. */
public class DirectorioService {

    public static final int MAX_NOMBRE = 60;
    public static final int MAX_TELEFONO = 20;
    public static final int MAX_NOTAS = 200;
    private static final Pattern TELEFONO = Pattern.compile("[0-9 +()\\-]*");

    private final ConexionBD bd;
    private final DirectorioDAO directorio;
    private final Permisos permisos;
    /** "proveedor" o "cliente", para los mensajes. */
    private final String singular;

    public DirectorioService(ConexionBD bd, DirectorioDAO directorio, Permisos permisos, String singular) {
        this.bd = bd;
        this.directorio = directorio;
        this.permisos = permisos;
        this.singular = singular;
    }

    public List<Contacto> listar(boolean incluirInactivos) {
        permisos.exigirJefe();
        return directorio.listar(incluirInactivos);
    }

    public Contacto crear(String nombre, String telefono, String notas) {
        Datos d = validar(nombre, telefono, notas);
        return bd.enTransaccion(c -> {
            permisos.exigirJefe();
            exigirNombreLibre(d.nombre(), null);
            return directorio.buscarPorId(directorio.insertar(d.nombre(), d.telefono(), d.notas())).orElseThrow();
        });
    }

    /** Cambia nombre, teléfono y notas (no si está activo). */
    public Contacto editar(long id, String nombre, String telefono, String notas) {
        Datos d = validar(nombre, telefono, notas);
        return bd.enTransaccion(c -> {
            permisos.exigirJefe();
            Contacto actual = exigir(id);
            exigirNombreLibre(d.nombre(), id);
            directorio.actualizar(id, d.nombre(), d.telefono(), d.notas(), actual.activo());
            return exigir(id);
        });
    }

    public Contacto cambiarActivo(long id, boolean activo) {
        return bd.enTransaccion(c -> {
            permisos.exigirJefe();
            Contacto actual = exigir(id);
            directorio.actualizar(id, actual.nombre(), actual.telefono(), actual.notas(), activo);
            return exigir(id);
        });
    }

    private Contacto exigir(long id) {
        return directorio.buscarPorId(id)
                .orElseThrow(() -> new ValidacionException("Ese " + singular + " ya no existe. Vuelve a abrir la lista."));
    }

    private void exigirNombreLibre(String nombre, Long propio) {
        directorio.buscarPorNombre(nombre).filter(otro -> propio == null || otro.id() != propio).ifPresent(otro -> {
            throw new ValidacionException("Ya existe el " + singular + " «" + otro.nombre() + "»"
                    + (otro.activo() ? "." : " (desactivado): reactívalo en lugar de darlo de alta otra vez."));
        });
    }

    private Datos validar(String nombre, String telefono, String notas) {
        String n = limpiar(nombre);
        if (n.isEmpty()) {
            throw new ValidacionException("Escribe el nombre del " + singular + ".");
        }
        if (n.length() > MAX_NOMBRE) {
            throw new ValidacionException("El nombre puede tener hasta " + MAX_NOMBRE + " letras.");
        }
        String t = limpiar(telefono);
        if (t.length() > MAX_TELEFONO || !TELEFONO.matcher(t).matches()) {
            throw new ValidacionException("Escribe el teléfono con números (puede llevar espacios, guiones o +), "
                    + "hasta " + MAX_TELEFONO + " caracteres.");
        }
        String o = notas == null ? "" : notas.trim();
        if (o.length() > MAX_NOTAS) {
            throw new ValidacionException("Las notas pueden tener hasta " + MAX_NOTAS + " letras.");
        }
        return new Datos(n, t, o);
    }

    private static String limpiar(String texto) {
        return texto == null ? "" : texto.trim().replaceAll("\\s+", " ");
    }

    private record Datos(String nombre, String telefono, String notas) {
    }
}
