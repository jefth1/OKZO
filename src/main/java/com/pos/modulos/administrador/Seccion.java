package com.pos.modulos.administrador;

/**
 * Secciones del panel del jefe, en el orden del menú. Las que aún no están construidas se muestran
 * como "próximamente" con la etapa en que llegan (para que el jefe sepa qué esperar).
 */
public enum Seccion {

    INICIO("Inicio", "Resumen y stock por acabarse"),
    PRODUCTOS("Productos", "Alta, precios y estado"),
    INVENTARIO("Inventario", "Entradas y ajustes"),
    CATEGORIAS("Categorías", "Agrupa tus productos"),
    PROVEEDORES("Proveedores", "Visitas, compras y productos"),
    CLIENTES("Clientes", "Directorio de clientes"),
    USUARIOS("Usuarios", "Cajeros y jefes"),
    DINERO("Dinero", "Lo que ganas, gastas e inviertes"),
    REPORTES("Reportes", "Día, semana, mes y más vendidos"),
    CORTES("Cortes de caja", "Historial con diferencias"),
    CONFIGURACION("Configuración", "Tienda y horario de alcohol");

    private final String titulo;
    private final String descripcion;

    Seccion(String titulo, String descripcion) {
        this.titulo = titulo;
        this.descripcion = descripcion;
    }

    public String titulo() {
        return titulo;
    }

    public String descripcion() {
        return descripcion;
    }

    /**
     * ¿La ve quien tiene esos permisos? El jefe, todas. Un cajero: Productos e Inventario con «Ver productos e
     * inventario» y Proveedores con «Proveedores»; las demás son del jefe.
     */
    public boolean permitida(boolean jefe, java.util.Set<com.pos.core.model.Permiso> permisos) {
        if (jefe) {
            return true;
        }
        return switch (this) {
            case PRODUCTOS, INVENTARIO -> permisos.contains(com.pos.core.model.Permiso.VER_INVENTARIO);
            case PROVEEDORES -> permisos.contains(com.pos.core.model.Permiso.PROVEEDORES);
            default -> false;
        };
    }

    /** Las secciones que ve, en el orden del menú. */
    public static java.util.List<Seccion> permitidas(boolean jefe, java.util.Set<com.pos.core.model.Permiso> permisos) {
        return java.util.Arrays.stream(values()).filter(s -> s.permitida(jefe, permisos)).toList();
    }

    /**
     * Cómo se llama el panel de la sesión: «Panel del jefe»; para un cajero, «Productos» (lo que el jefe le permite de
     * productos), o «Proveedores» si es lo único que puede ver.
     */
    public static String nombreDelPanelDeLaSesion() {
        com.pos.core.model.Usuario u = com.pos.core.session.Sesion.usuario();
        if (u.esJefe()) {
            return "Panel del jefe";
        }
        java.util.List<Seccion> suyas = permitidas(false, com.pos.app.Contenedor.permisos().deLaSesion());
        return suyas.equals(java.util.List.of(PROVEEDORES)) ? PROVEEDORES.titulo() : "Productos";
    }

    /** ¿El usuario de la sesión tiene panel? (El jefe siempre; un cajero, si el jefe le permitió alguna sección.) */
    public static boolean hayPanelParaLaSesion() {
        com.pos.core.model.Usuario u = com.pos.core.session.Sesion.usuario();
        return u.esJefe() || !permitidas(false, com.pos.app.Contenedor.permisos().deLaSesion()).isEmpty();
    }
}
