# Respuesta de Opus · Sección E1 · ronda 1

Sonnet aprobó (notas BAJA aplicadas en de95eeb). Astra y Sol pidieron cambios; todos corregidos. Suite: 174 pruebas.

## Astra r1
1. **Fechas nuevas con cifras viejas si falla la carga** → Reportes y Cortes vacían cifras, listas y detalle si la
   lectura falla (el error queda arriba); nunca hay cifras de otro periodo bajo la descripción.
2. **Inicio: el error de ventas se borraba y quedaban cifras viejas** → ventas y stock se cargan por separado; si
   fallan las ventas, los indicadores muestran "—" y el aviso queda junto a ellos (`mensajeVentas`).
3. **Indicador de ancho fijo** → el ancho sigue a la cifra (solo un mínimo de 9em); si no caben, pasan a la fila
   siguiente.
4. **Detalle de Inicio en cinco líneas** → los dos indicadores de Inicio son más anchos (`indicador-ancho`, 19em).
5. **"Elige un corte" sin cortes** → el detalle se oculta cuando no hay turnos.

## Sol r1
1. **[ALTA] Ganancia sin productos con neto cero pero costo distinto** → la ganancia suma todos; esos renglones se
   muestran. Prueba `laGananciaCuentaUnProductoCuyoNetoQuedoEnCeroPeroNoSuCosto`.
2. **[MEDIA] Costo de devoluciones a granel redondeado por separado** → costo sobre lo acumulado de la línea (incluye
   devoluciones de antes del periodo), como el reembolso de Caja. Prueba
   `dosDevolucionesAGranelRevientenExactamenteElCostoDeLaVenta` ($31.25/kg: 100 g y dos devoluciones de 50 g → 0).
3. **[MEDIA] Periodo nuevo con cifras viejas** → igual que Astra 1.
4. **[MEDIA] Inicio con cifras viejas al fallar** → igual que Astra 2.
5. **[MEDIA] "Sin costo" en un renglón con costo parcial; el aviso prometía corregir lo histórico** → "Sin costo" solo
   si ninguna venta tenía costo; si algunas sí, "$X (parcial)". El aviso dice que registrar el costo aplica a los
   cobros siguientes, y la explicación menciona que las ventas anteriores a V6 usan el costo actual. Prueba
   `unProductoVendidoConYSinCostoSeMarcaParcial`.
6. **[MEDIA] El filtro de cortes es por apertura sin decirlo** → "Viendo turnos abiertos el/del…" y lista vacía
   "No se abrió ningún turno de caja en estas fechas.". Prueba existente del turno que cruza la medianoche.
7. **[MEDIA] Detalle con estado viejo del turno** → `TurnoService.detalle` devuelve `DetalleCorte(turno, resumen)`
   leídos juntos; si el turno cambió (p. ej. Caja lo cerró), la lista se recarga conservando la selección.
8. **[MEDIA] `Periodo` armado a mano sin validar** → `generar` y `cortes` validan todo periodo (nulos, invertido,
   más de tres años). Prueba `unPeriodoArmadoAManoTambienSeValida`.
- **Choque `double` en promedios** → `Reportes.promedio` con enteros (mitad hacia arriba), usado en Reportes e Inicio.
