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

    /** Permiso con el que un cajero ve y agrega (proveedores); null = solo el jefe (clientes). */
    private final com.pos.core.model.Permiso verYAgregar;

    /** Lo que se comprueba antes de desactivar a alguien (un cliente que debe no se puede), dentro de la transacción. */
    private final java.util.function.LongConsumer antesDeDesactivar;

    public DirectorioService(ConexionBD bd, DirectorioDAO directorio, Permisos permisos, String singular,
                             com.pos.core.model.Permiso verYAgregar, java.util.function.LongConsumer antesDeDesactivar) {
        this.bd = bd;
        this.directorio = directorio;
        this.permisos = permisos;
        this.singular = singular;
        this.verYAgregar = verYAgregar;
        this.antesDeDesactivar = antesDeDesactivar;
    }

    /** Ver y agregar: el jefe, o un cajero con el permiso del directorio. Editar y desactivar siguen siendo del jefe. */
    private com.pos.core.model.Usuario exigirVerYAgregar() {
        return verYAgregar == null ? permisos.exigirJefe() : permisos.exigir(verYAgregar);
    }

    /** @param incluirInactivos solo para el jefe (un cajero ve los activos, que son con los que trabaja) */
    public List<Contacto> listar(boolean incluirInactivos) {
        return bd.enLectura(c -> {
            com.pos.core.model.Usuario u = exigirVerYAgregar();
            return directorio.listar(incluirInactivos && u.esJefe());
        });
    }

    public Contacto crear(String nombre, String telefono, String notas) {
        return crear(nombre, telefono, notas, com.pos.core.model.DiasVisita.NINGUNO);
    }

    /** @param dias días de visita del proveedor ({@link com.pos.core.model.DiasVisita}); 0 en clientes */
    public Contacto crear(String nombre, String telefono, String notas, int dias) {
        Datos d = validar(nombre, telefono, notas);
        return bd.enTransaccion(c -> {
            com.pos.core.model.Usuario quien = exigirVerYAgregar();
            if (!quien.esJefe()) {
                // Al cajero no se le dice si el otro está desactivado (no lo ve) ni que lo reactive (no puede)
                directorio.buscarPorNombre(d.nombre()).ifPresent(otro -> {
                    throw new ValidacionException("Ya hay un " + singular + " con ese nombre. Si no lo ves en la lista, "
                            + "pide al jefe que lo revise.");
                });
            }
            exigirNombreLibre(d.nombre(), null);
            long id = directorio.insertar(d.nombre(), d.telefono(), d.notas());
            if (dias != com.pos.core.model.DiasVisita.NINGUNO) {
                directorio.cambiarDias(id, dias);
            }
            return directorio.buscarPorId(id).orElseThrow();
        });
    }

    /**
     * Cambia nombre, teléfono y notas (no si está activo).
     *
     * @param original el registro como estaba al abrir el formulario: si otra ventana lo cambió, no se
     *                 guarda (se pisaría su corrección) y se avisa con la versión vigente
     * @throws ContactoDesactualizadoException si cambió desde que se abrió el formulario
     */
    public Contacto editar(long id, Contacto original, String nombre, String telefono, String notas) {
        return editar(id, original, nombre, telefono, notas, original.diasVisita());
    }

    /** Como {@link #editar(long, Contacto, String, String, String)}, con los días de visita del proveedor. */
    public Contacto editar(long id, Contacto original, String nombre, String telefono, String notas, int dias) {
        Datos d = validar(nombre, telefono, notas);
        return bd.enTransaccion(c -> {
            permisos.exigirJefe();
            Contacto actual = exigir(id);
            java.util.List<String> cambios = new java.util.ArrayList<>();
            if (!actual.nombre().equals(original.nombre())) {
                cambios.add("el nombre");
            }
            if (!actual.telefono().equals(original.telefono())) {
                cambios.add("el teléfono");
            }
            if (!actual.notas().equals(original.notas())) {
                cambios.add("las notas");
            }
            if (actual.diasVisita() != original.diasVisita()) {
                cambios.add("los días de visita");
            }
            if (!cambios.isEmpty()) {
                throw new ContactoDesactualizadoException(singular, cambios, actual);
            }
            exigirNombreLibre(d.nombre(), id);
            directorio.actualizar(id, d.nombre(), d.telefono(), d.notas(), actual.activo());
            if (dias != actual.diasVisita()) {
                directorio.cambiarDias(id, dias);
            }
            return exigir(id);
        });
    }

    public Contacto cambiarActivo(long id, boolean activo) {
        return bd.enTransaccion(c -> {
            permisos.exigirJefe();
            Contacto actual = exigir(id);
            if (!activo) {
                antesDeDesactivar.accept(id);
            }
            directorio.actualizar(id, actual.nombre(), actual.telefono(), actual.notas(), activo);
            return exigir(id);
        });
    }

    /** El registro cambió en otra ventana: trae la versión vigente para ponerse al día. */
    public static class ContactoDesactualizadoException extends ValidacionException {

        private final transient Contacto vigente;

        public ContactoDesactualizadoException(String singular, java.util.List<String> cambios, Contacto vigente) {
            super("Mientras editabas, alguien más cambió " + String.join(" y ", cambios) + " de este " + singular + ".");
            this.vigente = vigente;
        }

        public Contacto vigente() {
            return vigente;
        }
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
