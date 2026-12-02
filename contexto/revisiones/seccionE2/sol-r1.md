VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `ImportacionService.java:441` y `ImportacionService.java:452` — Una fórmula de Excel cuyo resultado es un error se convierte en una celda vacía. En «Alcohol», ese vacío se interpreta como «No» al dar de alta el producto (`ImportacionService.java:315` y `ImportacionService.java:363`).

   Por qué importa: Una bebida alcohólica puede quedar disponible en Caja fuera del horario permitido o en ley seca. Caja aplica el bloqueo según la clasificación del producto (`VentaService.java:84` y `VentaService.java:304`).

   Sugerencia: Marcar como error de fila las celdas con errores de Excel, incluidos los resultados de fórmulas, e indicar qué columna corregir.

2. [ALTA] `ImportacionService.java:250` y `ImportacionService.java:264` — Si la fila viene sin código y varios productos coinciden por nombre, se usa la primera coincidencia. El catálogo permite nombres repetidos (`V3__caja.sql:27`).

   Por qué importa: La entrada puede aumentar la existencia y sustituir el costo de otro producto. La vista previa muestra el nombre compartido sin identificar cuál de los productos recibirá la entrada.

   Sugerencia: Si hay varias coincidencias, bloquear esa fila, identificar los productos candidatos y pedir un código de barras para continuar.

3. [ALTA] `ImportacionService.java:168` — Al confirmar, se compara la huella del archivo y se recalculan las acciones, pero solo se aborta si aparecen errores o ya no hay cambios. Si se reasigna un código a otro producto activo de la misma unidad entre la vista previa y la confirmación, la entrada se aplica al producto nuevo sin volver a pedir confirmación (`ImportacionService.java:264` y `ImportacionService.java:286`).

   Por qué importa: La misma hoja puede modificar la existencia y el costo de un producto distinto al que revisó el jefe.

   Sugerencia: Comparar dentro de la transacción las acciones recalculadas con las aprobadas, incluida la identidad del producto. Si cambia el destino o la acción de una fila, revertir y mostrar la nueva vista previa.

4. [ALTA] `ExcelService.java:94` y `ExcelService.java:225` — La exportación publica el archivo antes de registrar la salida en SQLite. Si falla la transacción de bitácora o la segunda comprobación de permisos, el archivo queda en el destino y la interfaz presenta la operación como fallida (`VistaSeccion.java:104`).

   Por qué importa: Los datos pueden salir sin registro y el jefe puede reintentar creyendo que el archivo nunca se guardó.

   Sugerencia: Preparar el libro en un temporal, registrar el intento autorizado antes de publicar y dejar constancia del resultado. Si el archivo ya se publicó y falla el registro final, informar ese estado al jefe.

5. [ALTA] `Archivos.java:36` y `LibroExcel.java:170` — La aplicación puede añadir `.xlsx` después de que se cierra el selector y luego reemplaza el destino efectivo. Si el selector devuelve un nombre sin extensión, OKZO puede sobrescribir un `.xlsx` existente sin haber pedido confirmar ese archivo.

   Por qué importa: Una exportación o la descarga de una plantilla puede reemplazar un libro previo del jefe.

   Sugerencia: Resolver el nombre final antes de autorizar el reemplazo y pedir confirmación explícita si ese destino ya existe.

6. [MEDIA] `ImportacionService.java:286` y `ImportacionService.java:315` — La vista previa omite cambios que el servicio sí guarda. En una entrada muestra la cantidad y el saldo, pero omite el nuevo costo. En un alta muestra el precio y la existencia, pero omite si el producto quedó marcado como alcohol.

   Por qué importa: El jefe puede confirmar una carga sin poder revisar dos valores que afectan la ganancia estimada y las restricciones de venta.

   Sugerencia: Mostrar en el detalle de la fila el cambio de costo y, para las altas, «Alcohol: Sí» o «Alcohol: No».

7. [MEDIA] `ImportarDialogo.java:93` — Descargar la plantilla borra el aviso de validación y sustituye el nombre visible del archivo. La tabla y el botón «Importar» conservan el análisis anterior (`ImportarDialogo.java:150`).

   Por qué importa: El jefe puede creer que está por importar el archivo que acaba de guardar cuando el botón sigue aplicando el anterior.

   Sugerencia: Mantener visible el archivo analizado y su estado. Mostrar la confirmación de descarga junto al botón «Descargar plantilla».

8. [MEDIA] `ImportarDialogo.java:126`, `ImportarDialogo.java:156` y `VistaSeccion.java:100` — El análisis, la importación y la exportación se ejecutan directamente en los manejadores de JavaFX. Además, la vista previa toma el candado de escritura de SQLite durante la simulación (`ImportacionService.java:151` y `ConexionBD.java:138`).

   Por qué importa: Mientras se procesa un lote, la ventana no puede repintar ni responder a Esc. Si Caja está abierta en otro proceso, la simulación también puede hacerla esperar para cobrar.

   Sugerencia: Ejecutar el trabajo fuera del hilo de JavaFX, mostrar el estado de la operación y acotar el tiempo durante el que el análisis mantiene el candado de escritura.

9. [MEDIA] `ImportarDialogo.java:124` y `ImportarDialogo.java:154` — El diálogo solo maneja `ValidacionException` al analizar y guardar. Un fallo técnico de SQLite, como agotar la espera por una base ocupada, sale del manejador sin un mensaje en el diálogo (`ConexionBD.java:93`).

   Por qué importa: El jefe se queda sin saber qué pasó ni cómo reintentar. Si el fallo ocurre durante el análisis, la tabla ya se vació y el botón quedó deshabilitado.

   Sugerencia: Registrar la causa técnica en consola, mostrar un mensaje breve de recuperación en el diálogo y conservar el archivo elegido para reintentar.

10. [MEDIA] `ImportarDialogo.java:140` — Al detectar un error se selecciona la fila y se desplaza la tabla, pero no el cuerpo del diálogo. En `12d-jefe-importar-1000x640.png`, el aviso pide corregir el Excel y la fila con su causa queda fuera de la vista inicial.

    Por qué importa: En el tamaño mínimo con letra grande y densidad táctil, el jefe debe desplazarse para descubrir qué corregir.

    Sugerencia: Llevar el foco y el desplazamiento al primer error al terminar el análisis, o mostrar la fila, la columna y la corrección junto al aviso visible.

## Choques con el resto del proyecto

- La salida de archivos sin registro ante un fallo de SQLite contradice la decisión de auditar cada exportación (`contexto/05-modulos.md:276`).
- Convertir un error de Excel en «Alcohol: No» afecta el dato que usa Caja para aplicar las restricciones de horario y ley seca (`contexto/04-ux-seguridad.md:34`).

## Lo que está bien

- Los servicios exigen una sesión de jefe vigente para exportar y para operar sobre el inventario. La importación revierte el lote si una fila falla y registra la operación dentro de la misma transacción (`ExcelService.java:74`, `ReporteService.java:244`, `ImportacionService.java:175`).
- Tickets y renglones se leen en una sola transacción de lectura con fechas parametrizadas. Los textos se guardan como celdas de texto literal (`ReporteService.java:244`, `ReporteDAOSQLite.java:30`, `LibroExcel.java:105`).
- La captura `12b-jefe-importar-listo.png` distingue altas y entradas. La captura `12c-jefe-exportar-productos.png` confirma la cantidad exportada y el destino. La revisión fue estática, con las capturas adjuntas y los reportes de pruebas existentes.