package com.pos.core.model;

/** Eventos sensibles que se registran en la bitácora de auditoría. */
public enum Evento {
    CONFIGURACION_INICIAL,
    ALTA_USUARIO,
    ACCESO_BLOQUEADO,
    AUTORIZACION_FALLIDA,
    TURNO_ABIERTO,
    CORTE_CAJA,
    LINEA_QUITADA,
    VENTA_CANCELADA,
    DEVOLUCION,
    // Jefe · catálogo e inventario (Módulo 3)
    ALTA_PRODUCTO,
    CAMBIO_PRECIO,
    CAMBIO_COSTO,
    PRODUCTO_DESACTIVADO,
    PRODUCTO_REACTIVADO,
    AJUSTE_INVENTARIO,
    // Jefe · usuarios y configuración (sección D)
    CAMBIO_SECRETO,
    USUARIO_DESACTIVADO,
    USUARIO_REACTIVADO,
    CAMBIO_CONFIGURACION,
    // Jefe · Excel (sección E2)
    EXPORTACION_EXCEL,
    IMPORTACION_INVENTARIO,
    // Datos seguros (1.0.1)
    RESPALDO,
    /** Respaldo manual iniciado, fallido o cancelado (el correcto es RESPALDO). */
    RESPALDO_INTENTO,
    /** Restauración de un respaldo: preparada (en la base que se reemplaza) e instalada (en la restaurada). */
    RESTAURACION,
    /** El jefe cambió los permisos de un cajero (G3). */
    CAMBIO_PERMISOS,
    /** Un cajero cambió datos de un producto (nombre, código, marca de alcohol...) con su permiso (G3c). */
    PRODUCTO_EDITADO,
    /** El jefe aprobó un producto que dio de alta un cajero: Caja ya lo vende (G3c). */
    PRODUCTO_APROBADO,
    // Compras y dinero (1.1.0)
    /** Entró o salió dinero sin ser una venta: pago a proveedor, gasto, retiro, cambio… */
    MOVIMIENTO_DINERO,
    /** Se anuló una entrada o salida de dinero, con la autorización del jefe. */
    DINERO_ANULADO,
    COMPRA,
    COMPRA_ANULADA,
    /** El jefe instaló una versión nueva de OKZO desde la aplicación (1.1.0). */
    ACTUALIZACION,
    // Fiado (1.2.0)
    /** Una venta fiada que pasó del límite del cliente, con la autorización del jefe. */
    FIADO_SOBRE_LIMITE,
    /** El jefe corrigió lo que debe un cliente (deuda anterior, un error, perdonar una parte). */
    FIADO_AJUSTADO,
    // Caja (1.2.2)
    /** Se le puso a un renglón el precio de mayoreo del producto, o se le regresó el normal. */
    PRECIO_MAYOREO
}
