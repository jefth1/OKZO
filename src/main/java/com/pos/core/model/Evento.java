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
    DEVOLUCION
}
