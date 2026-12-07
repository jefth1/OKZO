# Respuesta a la ronda 1 · G2b

Los cambios siguen sin commit: `git diff cda6d29`. La suite completa pasa: 341 pruebas, 1 omitida.

## Sol

1. **[MEDIA] Después de «Corregir» seguía el pago de $1,000.** Corregido de otra forma: en vez de mandar al cajero a
   «Quitar último pago», «Corregir» lo hace por él.
   - `ConfirmacionDialogo.alCorregir(Runnable)` corre si el diálogo se cierra sin aceptar: «Corregir», Enter sobre
     él o Esc.
   - `CobroDialogo.corregirUltimoPago` hace lo siguiente:
     - quita el último pago, el que causó el cambio;
     - vuelve a elegir su método;
     - deja su monto escrito y seleccionado en «Monto» («1000.00»);
     - la ayuda dice «Se quitó el pago de $1,000.00: escribe el monto correcto y presiona Enter.»;
     - conserva los demás pagos.
   - Pruebas:
     - 15b: Enter en «Corregir» deja «Sin pagos todavía» y el monto 1000.00.
     - 15c: Esc también corrige. Después se escriben 600, Enter, Enter y «Dar el cambio» cobra con «Cambio $570.50».
2. **[MEDIA] Recarga fallida del corte.** Corregido.
   - `CorteDialogo.cargar` quita primero las cifras viejas y la diferencia; lo contado se conserva.
   - El resumen solo se guarda cuando todas las cifras están a la vista.
   - Un `ValidacionException` muestra su mensaje. Un fallo técnico dice «No se pudieron leer las cifras del corte.
     Presiona «Revisar y cerrar turno» para reintentar o Cancelar para volver a la caja.».
   - Ante `CorteDesactualizadoException`, el aviso de «revisa las cifras actualizadas» solo sale si la recarga funcionó.
- **Choque: la ayuda de Enter.** Corregido: con el total cubierto y un cambio de más de $500, la ayuda dice «Enter pide
  confirmar el cambio de $X.».

## Astra (aprobado)

1. **[BAJA] El efectivo recibido no se veía en la confirmación.** Corregido. El cuerpo dice «Total: $29.50. Efectivo
   recibido: $1,000.00. Revisa que el monto recibido esté bien escrito.». Con pagos combinados, suma solo el efectivo.

## Sonnet (aprobado)

1. Fallos técnicos: `CobroDialogo.cobrar` («No se pudo cobrar por un problema técnico; la venta no se registró. Vuelve
   a intentarlo.») y `CorteDialogo.confirmado` («…sigue abierto…») ahora atrapan `RuntimeException`.
2. Pruebas de «Dar el cambio» y de Esc: agregadas en 15c.
3. Los dos Enter del corte son el diseño vigente; no cambian.
4. `CAMBIO_GRANDE` va ahora junto a `cobrar()`, con su Javadoc.
