# Resumen · Sección E1 (Jefe: Inicio con ventas, Reportes y Cortes de caja)

**Aprobada por los tres revisores** (Sonnet r4, Astra r4, Sol r4), a esfuerzo medio y con capturas `11*`.
3 rondas completas + 1 de verificación. Suite final: 178 pruebas.

## Lo que cambió por la revisión
- **Cifras:** ganancia con todos los productos (también neto cero con costo); costo de devoluciones sobre lo
  acumulado (como el reembolso de Caja); "Sin costo" / "(parcial)" considerando ventas y devoluciones; promedio con
  enteros; todo `Periodo` validado en el servicio.
- **Concurrencia:** lecturas de reportes con `ConexionBD.enLectura` (DEFERRED) y diario WAL: foto coherente sin
  frenar los cobros de Caja.
- **Estados de error:** sin cifras de otro periodo al fallar; listas que dicen "No se pudo cargar…"; Inicio con
  avisos propios para ventas y stock; detalle de corte con título correcto, aviso en su tarjeta y recarga si el turno
  cambió de estado o de ventas.
- **Pantalla:** indicadores con el ancho de su cifra; listas con botones del tema (no TabPane); Enter aplica el rango;
  "Viendo turnos abiertos…" en Cortes; importes del desglose alineados a la derecha.

Detalle: `respuesta-r1..r3.md` y los reportes de cada revisor en esta carpeta.
