# Respuesta a la ronda 1 de Astra y Sol · G2c

Las correcciones están en el commit «G2c/G2d/G2e: correcciones de la revisión», después de 32ae961. Para G2c,
revisa `git diff cb6b7b1 HEAD -- src/main/java/com/pos/modulos/trabajador src/main/java/com/pos/core/service/VentaService.java src/test/java/com/pos/core/service/CajaReglasTest.java`
y la prueba `VistasTest.alReanudar…`. La suite completa pasa: 360 pruebas, 1 omitida.

## Astra

1. **[MEDIA] El aviso de precio se perdía al quitar.** Corregido. Después de «Quitar del ticket», el aviso dice qué
   se quitó y vuelve a mostrar los precios cambiados de lo que se queda (captura nueva `16a2-reanudar-quitado`).
2. **[MEDIA] «Cobrar» destacado con la venta bloqueada.** Atendido por otro camino.
   - Cobrar (F12 o el botón) ya no abre la captura de pagos si hay productos que ya no se venden. Primero llama a
     `VentaService.revisarCatalogo(ticket)` y vuelve a ofrecer las opciones de G2c: con todos, el diálogo con
     «Dejar en pausa» como acción primaria; con algunos, «Quitar del ticket». `VistasTest` lo comprueba después de
     «Volver».
   - No lo deshabilito: el catálogo puede cambiar en cualquier momento, sin que Caja se entere, y un botón gris sin
     explicación confundiría más que el diálogo que dice qué hacer.
3. **[BAJA] Singular en el plural.** Corregido. Con varios productos dice «…ya no están a la venta (el jefe los
   desactivó o les cambió la unidad). Para cobrar, quita estos productos del ticket; los demás se quedan.».

## Sol

1. **[MEDIA] El aviso de precio se perdía.** Corregido, igual que Astra 1.
2. **[MEDIA] «Quítalo y vuelve a agregarlo» no se puede seguir con un solo renglón.** Corregido. Ahora dice
   «agrégalo otra vez y después quita el renglón anterior»: con otro precio, el producto va en un renglón aparte, y
   el anterior ya no es el último.
3. **[MEDIA] F12 abría el cobro con renglones que se iban a rechazar.** Corregido, igual que Astra 2. La validación
   al finalizar el cobro sigue igual.
4. **[MEDIA] Una transacción por renglón.** Corregido con el nuevo `VentaService.quitarVarios(ticket, posiciones)`:
   - verifica la toma y las posiciones;
   - rechaza quitar todos los renglones de una reanudada;
   - registra todas las bajas en una sola transacción;
   - cambia el ticket solo después de guardar, así que se quita todo o nada.

   Pruebas: `CajaReglasTest.lasPosicionesNoContiguas…`, ahora con `quitarVarios` y las dos bajas en la bitácora, y
   `quitarTodosLosRenglonesDeUnaReanudadaSeRechazaSinTocarNada`.
