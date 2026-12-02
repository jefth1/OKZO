# Respuesta de Opus · Sección E1 · ronda 2

Sonnet aprobó (3 BAJA; dos aplicadas). Astra y Sol pidieron cambios; corregidos. Suite: 176 pruebas.

## Astra r2
1. **Lista vacía por error decía "no hubo actividad"** → Reportes y Cortes cambian el mensaje de la lista vacía a
   "No se pudo cargar … Vuelve a elegir el periodo para reintentar." mientras dure el error.
2. **Título del detalle de un corte quedaba del anterior** → se pone al elegir la fila; si falla la lectura, el aviso
   va dentro de la tarjeta ("No se pudo cargar el detalle de este corte…").
3. **Importes del desglose sin alinear** → columna de importes alineada a la derecha.

## Sol r2
1. **"Sin costo" con costo neto de una devolución** → los indicadores de costo consideran ventas y devoluciones: si
   alguna tiene costo se muestra el costo neto, "(parcial)" si a alguna le falta. Prueba
   `unaVentaSinCostoYLaDevolucionDeOtraConCostoMuestranElCostoNeto`.
2. **Enter en el último día no aplicaba el rango** → filtro de teclado en el DatePicker (con el calendario cerrado):
   Enter en "hasta" aplica; en "desde" pasa a "hasta". La prueba de pantalla usa un evento de Enter.
3. **Mensajes de lista vacía en error / "Más vendidos" con todo devuelto** → igual que Astra 1; "Más vendidos" vacío
   tras una consulta exitosa dice "No hay productos con movimientos netos en este periodo."
4. **Título del detalle viejo** → igual que Astra 2.
5. **Fila y detalle del turno abierto no cuadraban tras una venta** → se comparan también número de ventas y total
   vendido; si difieren, la lista se recarga conservando el turno elegido.
6. **Stock de Inicio viejo si falla** → la tarjeta se vacía y avisa dentro de ella que no se pudo consultar.
