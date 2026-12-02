VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `ExcelService.java:235`, `LibroExcel.java:180` y `ConexionBD.java:84` — El archivo se mueve al destino antes de confirmar la transacción de bitácora. Si falla el `commit` después del movimiento, el archivo queda publicado y la pantalla informa que la exportación falló (`VistaSeccion.java:111`). Además, el temporal recibe permisos `0644` antes de la segunda comprobación de permisos y del registro.
   
   Por qué importa: Una exportación puede quedar disponible sin constancia persistida. En una carpeta compartida, el temporal puede quedar accesible antes de que se autorice la publicación.
   
   Sugerencia: Mantener el temporal privado, confirmar un registro de exportación pendiente antes de publicar y registrar el resultado después. Si el archivo ya se publicó y falla el registro final, informar ese estado al jefe.

2. [ALTA] `VistaSeccion.java:105`, `ExcelService.java:236` y `Permisos.java:55` — La exportación en segundo plano vuelve a consultar la sesión global al publicar. El trabajo queda sin vínculo con el inicio de sesión que lo solicitó. El jefe puede cerrar sesión mientras se genera el libro (`BarraSuperiorController.java:31`, `Navegador.java:76`).
   
   Por qué importa: Si otro jefe entra antes de la comprobación final, el archivo solicitado por el primero puede publicarse y quedar atribuido al segundo. `Sesion.java:12` documenta que ese estado carece de sincronización y se usa desde el hilo de JavaFX.
   
   Sugerencia: Vincular el trabajo al identificador del inicio de sesión que lo solicitó y verificar de forma segura entre hilos que sigue vigente al publicar. Revalidar en el servicio el rol, el estado y la versión del usuario de esa misma sesión.

3. [ALTA] `Archivos.java:49` y `LibroExcel.java:190` — El nombre alternativo al añadir `.xlsx` se comprueba en el selector, pero la publicación posterior reemplaza el destino. Dos exportaciones en segundo plano pueden elegir el mismo nombre alternativo antes de que exista (`VistaSeccion.java:98`).
   
   Por qué importa: La segunda puede sobrescribir el libro de la primera aunque el jefe nunca haya confirmado reemplazar ese destino. La prueba de `JefeExcelTest.java:292` verifica el nombre devuelto por el selector y termina antes de publicar.
   
   Sugerencia: Conservar la autorización de reemplazo como parte de la elección. Para un nombre generado, publicar sin sobrescribir y resolver cualquier colisión al guardar.

4. [ALTA] `ImportacionService.java:195`, `ImportacionService.java:311` y `ImportacionService.java:323` — Si la columna «Unidad» está vacía, la entrada usa la unidad vigente al recalcular. La confirmación compara fila, acción e identificador del producto, por lo que acepta un cambio de unidad para ese mismo producto. El catálogo permite cambiarla antes del primer movimiento si el producto tampoco está en una venta abierta (`ProductoService.java:133`).
   
   Por qué importa: El jefe puede aprobar cinco piezas y terminar registrando cinco kilos, con el costo aplicado por kilo.
   
   Sugerencia: Llevar la unidad aprobada en cada entrada y compararla dentro de la transacción. Si cambió, revertir el lote y pedir confirmación con la nueva vista previa.

5. [ALTA] `ImportacionService.java:439`, `ImportacionService.java:455` y `ImportacionService.java:400` — Dos encabezados que se reconocen como la misma columna se aceptan y sus celdas se guardan bajo la misma clave. Una columna «Alcohol» duplicada puede sustituir un «Sí» o un error de Excel por un vacío, que el alta interpreta como «No».
   
   Por qué importa: El producto puede quedar clasificado como no alcohólico y saltarse las restricciones de horario y ley seca en Caja.
   
   Sugerencia: Rechazar los encabezados reconocidos que estén duplicados tras normalizarlos e indicar qué columnas corregir antes de procesar las filas.

6. [MEDIA] `ReportesSeccion.java:102`, `ReportesSeccion.java:112` y `CortesSeccion.java:72` — El trabajo en segundo plano lee el reporte o el periodo mutable de la pantalla después de que se solicitó la exportación. La navegación por periodos sigue disponible mientras se ejecuta (`VistaSeccion.java:103`).
   
   Por qué importa: Al cambiar de periodo después de guardar, el libro puede contener cifras de otro rango. Si una recarga de Reportes falla y deja `actual` en `null`, también puede fallar una exportación que ya se había solicitado.
   
   Sugerencia: Capturar en el hilo de JavaFX el reporte o periodo elegido al pulsar el botón y pasar ese valor al trabajo en segundo plano.

7. [MEDIA] `ImportacionService.java:326` e `InventarioService.java:67` — Una entrada con costo de `0` puede mostrar «Costo: $X → $0.00» en la vista previa. El servicio interpreta `0` como costo desconocido y conserva el costo del catálogo.
   
   Por qué importa: El jefe confirma un cambio de costo que el sistema no aplicará. Ese costo sigue usándose en la ganancia estimada de los cobros siguientes.
   
   Sugerencia: Usar el costo efectivo que dejó la entrada para componer el detalle y explicar que un `0` conserva el costo del catálogo.

8. [MEDIA] `ImportarDialogo.java:202` y `ImportarDialogo.java:207` — Tras un fallo técnico al importar, se reactiva el botón y aparece un aviso de reintento, pero el resumen sigue diciendo «Importando…».
   
   Por qué importa: El jefe recibe dos estados incompatibles y pierde los conteos del lote que está por reintentar.
   
   Sugerencia: Restaurar los conteos de la vista previa al terminar con error y conservar el aviso de reintento.

## Choques con el resto del proyecto

- Publicar el archivo antes del `commit` permite que quede disponible sin el registro exigido por `contexto/05-modulos.md:279`.
- Recalcular una entrada en otra unidad sin volver a confirmarla contradice la protección de la unidad capturada de `contexto/05-modulos.md:160`.
- Leer el reporte al arrancar el trabajo en segundo plano puede exportar un reporte distinto del que veía el jefe al solicitarlo (`contexto/05-modulos.md:279`).

## Lo que está bien

- La importación verifica la huella del archivo, revierte el lote si una fila falla y registra la importación en la misma transacción. La vista previa también bloquea nombres ambiguos sin código y detecta errores de Excel en las celdas reconocidas (`ImportacionService.java:175`, `ImportacionService.java:206`, `ImportacionService.java:285`, `ImportacionService.java:296`, `ImportacionService.java:481`).
- Tickets y renglones se leen juntos con fechas parametrizadas. Los textos del libro se escriben como valores literales (`ReporteService.java:244`, `ReporteDAOSQLite.java:32`, `LibroExcel.java:105`).
- La captura `12d-jefe-importar-1000x640.png` ya muestra la primera fila con error y qué corregir. Las capturas de éxito confirman altas y entradas en Inventario, y cantidad y destino en Productos (`ImportarDialogo.java:177`, `InventarioSeccion.java:148`, `VistaSeccion.java:105`).
- Revisión estática del código y las capturas adjuntas. No ejecuté pruebas ni modifiqué archivos.