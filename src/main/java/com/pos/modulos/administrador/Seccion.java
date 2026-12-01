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
    PROVEEDORES("Proveedores", "Directorio de proveedores", "la siguiente etapa"),
    CLIENTES("Clientes", "Directorio de clientes", "la siguiente etapa"),
    USUARIOS("Usuarios", "Cajeros y jefes", "la siguiente etapa"),
    REPORTES("Reportes", "Día, semana, mes y más vendidos", "la etapa de reportes"),
    CORTES("Cortes de caja", "Historial con diferencias", "la etapa de reportes"),
    CONFIGURACION("Configuración", "Tienda y horario de alcohol", "la siguiente etapa");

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
}
