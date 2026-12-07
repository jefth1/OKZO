package com.pos.modulos.administrador;

/**
 * Secciones del panel del jefe, en el orden del menú. Las que aún no están construidas se muestran
 * como "próximamente" con la etapa en que llegan (para que el jefe sepa qué esperar).
 */
public enum Seccion {

    INICIO("Inicio", "Resumen y stock por acabarse", null),
    PRODUCTOS("Productos", "Alta, precios y estado", null),
    INVENTARIO("Inventario", "Entradas y ajustes", null),
    CATEGORIAS("Categorías", "Agrupa tus productos", null),
    PROVEEDORES("Proveedores", "Directorio de proveedores", null),
    CLIENTES("Clientes", "Directorio de clientes", null),
    USUARIOS("Usuarios", "Cajeros y jefes", null),
    REPORTES("Reportes", "Día, semana, mes y más vendidos", null),
    CORTES("Cortes de caja", "Historial con diferencias", null),
    CONFIGURACION("Configuración", "Tienda y horario de alcohol", null);

    private final String titulo;
    private final String descripcion;
    /** null si ya está disponible; si no, en qué etapa llega. */
    private final String llegaEn;

    Seccion(String titulo, String descripcion, String llegaEn) {
        this.titulo = titulo;
        this.descripcion = descripcion;
        this.llegaEn = llegaEn;
    }

    public String titulo() {
        return titulo;
    }

    public String descripcion() {
        return descripcion;
    }

    public boolean disponible() {
        return llegaEn == null;
    }

    public String llegaEn() {
        return llegaEn;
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

    /** ¿El usuario de la sesión tiene panel? (El jefe siempre; un cajero, si el jefe le permitió alguna sección.) */
    public static boolean hayPanelParaLaSesion() {
        com.pos.core.model.Usuario u = com.pos.core.session.Sesion.usuario();
        return u.esJefe() || !permitidas(false, com.pos.app.Contenedor.permisos().deLaSesion()).isEmpty();
    }
}
