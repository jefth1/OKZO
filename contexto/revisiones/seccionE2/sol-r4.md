VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `Archivos.java:42`, `Archivos.java:47` y `LibroExcel.java:208` — `Archivos` deduce que el jefe autorizó el reemplazo consultando `Files.exists` después de que se cierra el selector. Si un archivo aparece entre la decisión del selector y esa consulta, OKZO permite sobrescribirlo aunque el selector haya aceptado un nombre libre.

   Por qué importa: Se puede perder un libro sin confirmación del jefe. `JefeExcelTest.java:420` cubre el caso en que el archivo aparece después de `guardarExcel`, así que deja fuera ese intervalo.

   Sugerencia: Usar la confirmación explícita para autorizar el reemplazo. Si el selector solo devuelve la ruta, conservar el guardado sin sobrescritura hasta que OKZO obtenga esa confirmación.

2. [ALTA] `LibroExcel.java:238` y `LibroExcel.java:245` — Cuando falla el enlace duro, la alternativa vuelve a `Files.move` sin opciones. Verifiqué que el proveedor Unix del Temurin instalado consulta el destino y luego ejecuta `rename` en pasos separados.

   Por qué importa: En un destino sin enlaces duros, otro proceso puede crear el archivo entre esos pasos y perderlo cuando termine la exportación. El bloqueo de `Sesion.java:69` solo coordina hilos de la misma instancia.

   Sugerencia: Usar una operación de publicación que falle si el destino existe. Si el sistema de archivos carece de esa garantía, pedir otra ubicación con un mensaje claro.

3. [ALTA] `ImportacionService.java:463`, `ImportacionService.java:519` y `ImportacionService.java:538` — Los ceros iniciales se conservan para un número directo como `123` con formato `00000`. Para una fórmula numérica, el `DataFormatter` de POI 5.3.0 devuelve por defecto el texto de la fórmula. Así, `=100+23` con formato `00000` termina buscándose como `123`. El valor numérico `0` mostrado como `00000` también se reduce a `0` porque la comparación elimina todos los ceros.

   Por qué importa: La importación puede sumar existencias y actualizar el costo de un producto distinto, o dar de alta el código equivocado (`ImportacionService.java:308`, `ImportacionService.java:336`).

   Sugerencia: Aplicar el formato al resultado numérico guardado de la fórmula y conservar los códigos compuestos solo por ceros. Si el código es ambiguo, pedir que la celda se capture como texto.

4. [MEDIA] `Sesion.java:49`, `Sesion.java:69` y `ExcelService.java:266` — «Cerrar sesión» espera en el hilo de JavaFX mientras la publicación mantiene el bloqueo. Dentro del bloqueo quedan los reintentos por colisión, las operaciones de disco y el cambio de permisos (`Navegador.java:83`, `LibroExcel.java:215`, `LibroExcel.java:226`).

   Por qué importa: Si una unidad externa o una carpeta de red tarda en responder, la ventana deja de responder al intentar cerrar sesión y el jefe no ve qué está esperando.

   Sugerencia: Coordinar la espera fuera del hilo de JavaFX, mostrar el estado del cierre y conservar la comprobación de sesión en el paso que publica el archivo.

5. [MEDIA] `VistaSeccion.java:129`, `VistaSeccion.java:142` y `PanelAdministradorController.java:112` — El resultado pendiente ocupa un único campo. Si terminan dos exportaciones de Reportes mientras el jefe está en otra sección, la última sustituye a la primera. Si una exportación termina mientras está abierto Apariencia, volver al panel restaura la sección sin llamar a `mostrarPendiente()` (`ReportesSeccion.java:97`, `ReportesSeccion.java:105`, `Navegador.java:103`).

   Por qué importa: El jefe puede perder la ruta final de un libro o el aviso de que quedó pendiente el cierre en la bitácora. Al volver de Apariencia puede quedarse viendo «Exportando…» hasta que navegue de nuevo.

   Sugerencia: Conservar cada resultado hasta mostrarlo y recuperar los avisos tanto al volver a la sección como al restaurar el panel desde Apariencia.

## Choques con el resto del proyecto

- La sobrescritura sin confirmación contradice `contexto/05-modulos.md:276`. La pérdida de ceros en códigos numéricos contradice `contexto/05-modulos.md:307`.
- El bloqueo al cerrar sesión y la pérdida de avisos incumplen el trabajo en segundo plano y la recuperación del resultado descritos en `contexto/05-modulos.md:284` y `contexto/05-modulos.md:288`.

## Lo que está bien

- Si el cierre de sesión se completa antes de publicar, la exportación omite la publicación e intenta registrar «Cancelada» (`Sesion.java:69`, `ExcelService.java:271`).
- Si cambia el costo previo, la importación revierte el lote y vuelve a presentar la vista previa para revisión (`ImportacionService.java:185`, `ImportacionService.java:201`, `ImportarDialogo.java:212`).
- El formato `00000` conserva `00123` en celdas numéricas directas y el detalle señala cuándo el nombre del archivo difiere del producto encontrado (`JefeExcelTest.java:366`, `ImportacionService.java:382`). Verificación estática del commit `e42523e` y de las bibliotecas instaladas.