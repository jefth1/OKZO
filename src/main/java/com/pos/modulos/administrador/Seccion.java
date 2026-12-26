package com.pos.modulos.administrador;

/** Secciones del panel, en el orden del menú. La descripción sale en las tarjetas de Inicio: en una línea. */
public enum Seccion {

    INICIO("Inicio", "Resumen y stock por acabarse"),
    PRODUCTOS("Productos", "Precios y existencias"),
    PROVEEDORES("Proveedores", "Visitas y compras"),
    CLIENTES("Clientes", "Directorio de clientes"),
    USUARIOS("Usuarios", "Cajeros y jefes"),
    DINERO("Dinero", "Lo que ganas y gastas"),
    REPORTES("Reportes", "Ventas y ganancia"),
    CORTES("Cortes de caja", "Cierres y diferencias"),
    CONFIGURACION("Configuración", "Tienda, ticket y más");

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

    /** La tecla que la abre, la misma que en Caja; vacía si no tiene. */
    public String tecla() {
        return switch (this) {
            case CLIENTES -> "F2";
            case PRODUCTOS -> "F3";
            case PROVEEDORES -> "Ctrl+D";
            case CONFIGURACION -> "Ctrl+G";
            default -> "";
        };
    }

    /** Se abre de vez en cuando: en el menú va bajo «Más». */
    public boolean deVezEnCuando() {
        return this == USUARIOS || this == CORTES || this == CONFIGURACION;
    }

    /**
     * ¿La ve quien tiene esos permisos? El jefe, todas. Un cajero: Productos con «Ver productos e inventario» y
     * Proveedores con «Proveedores»; las demás son del jefe.
     */
    public boolean permitida(boolean jefe, java.util.Set<com.pos.core.model.Permiso> permisos) {
        if (jefe) {
            return true;
        }
        return switch (this) {
            case PRODUCTOS -> permisos.contains(com.pos.core.model.Permiso.VER_INVENTARIO);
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
}
