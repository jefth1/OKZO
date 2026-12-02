# Respuesta de Opus · Sección E1 · ronda 3

Sonnet aprobó (2 BAJA, aplicadas). Astra y Sol pidieron cambios; corregidos. Suite: 178 pruebas. Desde aquí, rondas
de verificación.

1. **Aviso de costo "se vendieron" con devoluciones (Astra 1, Sol 2)** → "Hay ventas o devoluciones sin costo
   registrado (N productos): la ganancia estimada usa $0.00 de costo en esos movimientos. Registrar el costo en
   Productos lo aplica a los cobros siguientes."
2. **Reintento imposible con un solo turno (Astra 2, Sol 3)** → "No se pudo cargar el detalle de este corte. Vuelve a
   elegir el periodo para reintentar."
3. **[MEDIA] Reportes con transacción IMMEDIATE frenaban a Caja (Sol 1)** → `ConexionBD.enLectura` (DEFERRED, solo
   lectura) y diario **WAL** en todas las conexiones: el reporte ve una foto coherente y Caja escribe sin esperar.
   `ReporteService` y `TurnoService.detalle` la usan. Prueba `elReporteLeeUnaFotoCoherenteSinFrenarACaja` (dos
   conexiones: la escritura confirma al instante mientras el reporte lee, y el reporte sigue viendo la misma foto).
