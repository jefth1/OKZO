# Respuesta de Opus · Sección E2 · ronda 1

Sonnet aprobó (5 BAJA, aplicadas). Astra y Sol pidieron cambios; todos corregidos. Suite: 193 pruebas.

## Astra r1
1. **Primer error fuera de la vista a 1000 × 640** → al terminar la vista previa el cuerpo del diálogo se desplaza
   hasta el bloque Archivo/Resumen/Detalle (`Dialogo.desplazarHasta`); el primer error queda elegido y su detalle a
   la vista. Captura `12d`.
2. **Descargar la plantilla tapaba el archivo elegido** → la plantilla avisa en su propia línea junto a sus botones;
   no toca el archivo elegido ni los errores de su vista previa.
3. **Acciones de Inventario en un HBox** → `FlowPane` con `opciones` (bajan de fila si no caben).
4. **"columna «Qué pasará»" confundía** → "Revisa el detalle de cada fila con error, corrige esas filas en Excel y
   vuelve a elegir el archivo."
- Choque: alto de la tabla en px → clase `.tabla-importacion` (16em).

## Sol r1
1. **[ALTA] Error de Excel leído como vacío («Alcohol» = No)** → una celda con error (o fórmula con resultado de
   error) es error del renglón y dice qué columna corregir. Prueba `unaCeldaConErrorDeExcelEsErrorYNoUnVacio`.
2. **[ALTA] Nombres repetidos: se tomaba el primero** → sin código y con varios productos del mismo nombre, error que
   pide el código. Prueba `sinCodigoYConVariosProductosDelMismoNombreNoSeAdivina`.
3. **[ALTA] Destino distinto al aprobado** → `importar(archivo, vistaAprobada)` compara fila, acción y producto
   destino (`Renglon.productoId`); si algo cambió no guarda y el diálogo muestra la vista nueva. Prueba
   `siCambiaElDestinoDeUnaFilaDespuesDeLaVistaPreviaNoSeImporta`.
4. **[ALTA] Archivo publicado antes de la bitácora** → se prepara en un temporal y se publica dentro de la misma
   transacción que registra la bitácora (y vuelve a exigir al jefe): sin registro no hay archivo.
5. **[ALTA] Agregar «.xlsx» podía sobrescribir sin confirmar** → si el archivo con extensión existe, se usa
   «nombre (2).xlsx». Prueba `agregarLaExtensionNuncaReemplazaUnArchivoQueNoSeEligio`.
6. **[MEDIA] Vista previa sin costo ni alcohol** → entrada: "Costo: $A → $B"; alta: costo (o "Sin costo") y
   "Alcohol: Sí/No".
7. **[MEDIA] Plantilla tapaba el estado** → igual que Astra 2.
8. **[MEDIA] Trabajo en el hilo de la pantalla; candado durante la simulación** → leer, importar y exportar corren
   en `SegundoPlano` (los botones y Esc se desactivan y se dice "Revisando el archivo…" / "Importando…"). El candado
   de la simulación queda como limitación conocida documentada (la vista previa debe correr los servicios reales
   para ser fiel; dura segundos aun con 5,000 renglones).
9. **[MEDIA] Fallas técnicas sin mensaje** → el diálogo muestra qué hacer y conserva el archivo elegido; el detalle
   técnico va a la consola.
10. **[MEDIA] Primer error fuera de la vista** → igual que Astra 1.
