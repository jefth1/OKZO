VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `src/main/java/com/pos/core/datos/InspectorBase.java:72` — Un archivo vigente de cero bytes se acepta como una base legible de versión 0. `Arranque.java:167` permite abrirlo y `PuestaEnMarcha.java:107` aplica las migraciones y puede mostrar el asistente inicial aunque exista `instalada`.
   Por qué importa: Si la base de una tienda existente queda truncada a cero bytes, OKZO permite configurar una tienda vacía sin pasar por Recuperación ni pedir «EMPEZAR DE CERO».
   Sugerencia: Aceptar una base vacía únicamente como parte de una instalación o reinicio explícito que se pueda identificar al volver a arrancar. Validar también las tablas de operación que corresponden a la versión declarada antes de aceptar una base existente.

2. [ALTA] `src/main/java/com/pos/core/datos/Arranque.java:136` — La rama de traslado interrumpido puede apartar la vigente, repetir el traslado o borrar `traslado-en-curso` antes de comprobar la versión. Además, `Arranque.java:195` puede marcar una base en la ruta vieja sin verificar que su esquema sea de la 1.0.0.
   Por qué importa: Una vigente de versión posterior que conserve el identificador del traslado puede sufrir cambios antes del aviso de incompatibilidad. Una base de versión posterior en la ruta vieja también puede terminar con sus tablas renombradas si el inspector no encuentra un jefe.
   Sugerencia: Comprobar la versión antes de cualquier movimiento, renombrado o eliminación de marcas. Limitar las escrituras en la ruta vieja a un esquema compatible verificado bajo el bloqueo exclusivo.

3. [ALTA] `src/main/java/com/pos/core/datos/Arranque.java:195` — La decisión de marcar una base vieja sin jefe se toma antes de obtener el bloqueo exclusivo. `Traslado.java:145` consigue el bloqueo y renombra las tablas sin volver a comprobar si ya hay un jefe.
   Por qué importa: Si el portable 1.0.0 termina de configurar su tienda entre la inspección y el bloqueo, OKZO puede marcar una base que ya contiene datos y omitir el aviso al jefe.
   Sugerencia: Releer el estado de la base con la misma conexión exclusiva antes de marcarla. Si ya tiene jefe, conservarla y registrar el aviso previsto.

4. [ALTA] `src/main/java/com/pos/core/datos/Arranque.java:139` — Al reanudar un traslado con la vieja sin marca y sin vigente, se elimina el temporal sin comprobar su identificador. La misma rama permite reintentar aunque `leerEnCurso()` haya devuelto `null` por una marca vacía o ilegible.
   Por qué importa: Se puede borrar una copia publicable o modificar archivos cuando la evidencia del traslado es inconsistente. `ArranqueTest.java:223` cubre un temporal a medio escribir, pero deja sin cubrir una copia completa con identificador coincidente o distinto.
   Sugerencia: Verificar la marca y el identificador del temporal. Apartar la copia completa del mismo traslado y conservar los archivos cuando su procedencia sea incierta.

5. [ALTA] `src/main/java/com/pos/core/datos/Traslado.java:184` — «Empezar de cero» mueve el `.db` antes que su WAL y SHM. Si se interrumpe entre movimientos, `Arranque.java:223` omite el apartado al reintentar porque el `.db` ya falta y puede crear el archivo vacío con el WAL anterior todavía en la ruta vigente.
   Por qué importa: El archivo apartado y su WAL pueden quedar separados. Las transacciones que solo estaban en el WAL dejan de acompañar a la copia que el usuario espera conservar.
   Sugerencia: Hacer reanudable el apartado del conjunto, con un destino registrado antes del primer movimiento. Impedir la creación de la base vacía hasta completar y verificar el apartado.

6. [ALTA] `src/main/java/com/pos/core/datos/CarpetaDatos.java:135` — La sincronización del directorio silencia cualquier `IOException`, también en Linux. `Traslado.java:89` continúa con la marca de la vieja aunque no haya podido confirmar que el nombre de la copia publicada quedó guardado en disco.
   Por qué importa: Un fallo de sincronización seguido de un apagón puede dejar la vieja marcada y la vigente sin publicar de forma duradera. OKZO podría ir a Recuperación en lugar de completar el traslado.
   Sugerencia: Propagar los fallos de sincronización en plataformas donde el paso es necesario. Marcar la vieja solo después de confirmar la publicación duradera de la vigente.

7. [MEDIA] `src/main/java/com/pos/core/datos/Traslado.java:300` — La copia previa al traslado se valida con `InspectorBase.java:67`, que ejecuta `quick_check`. El paso de publicación aprobado exige `integrity_check`.
   Por qué importa: La verificación rápida omite comprobaciones de índices y restricciones de unicidad antes de publicar la copia y retirar la base vieja de operación.
   Sugerencia: Aplicar `integrity_check` a la copia temporal antes de publicarla y conservar `quick_check` para la inspección de arranque.

8. [MEDIA] `src/main/java/com/pos/core/datos/InspectorBase.java:86` — Una base bloqueada o sin permiso de lectura se clasifica igual que una dañada. `RecuperacionController.java:31` afirma que los datos están dañados y ofrece empezar de cero.
   Por qué importa: Un problema de acceso que se puede corregir conduce a una pantalla que propone reiniciar la tienda.
   Sugerencia: Distinguir bloqueo, falta de acceso y corrupción. Ante bloqueo o falta de permisos, explicar qué corregir y ofrecer salir para volver a intentar.

9. [MEDIA] `src/main/java/com/pos/modulos/administrador/secciones/InicioSeccion.java:63` — El aviso pide «borra esa copia anterior» justo después de identificar otra base con datos. Tampoco explica que las ventas ya registradas en ella siguen aparte.
   Por qué importa: El jefe puede entender que debe borrar la base o que cerrar la aplicación anterior incorporará esas ventas al historial vigente.
   Sugerencia: Pedir que cierre la aplicación anterior y deje de usarla, indicar que conserve su base y aclarar que los movimientos ya registrados siguen separados.

## Choques con el resto del proyecto

- `contexto/05-modulos.md:352` exige respetar el orden de arranque y conservar los archivos cuando la evidencia del traslado no cuadra. `contexto/05-modulos.md:384` exige avisar y salir antes de escribir sobre una base de versión posterior. Los hallazgos 1, 2 y 4 muestran rutas que incumplen esas reglas.
- `src/main/java/com/pos/app/PuestaEnMarcha.java:53` incluye la ruta de la carpeta en el aviso de fallo técnico, pese a `contexto/04-ux-seguridad.md:36`. La ruta puede quedar en consola y el aviso puede conservar los pasos para reintentar.

## Lo que está bien

El candado se toma antes de inspeccionar o abrir la base, y el renombrado de tablas y la marca de traslado se confirman en una sola transacción. `src/main/java/com/pos/app/PuestaEnMarcha.java:38`, `src/main/java/com/pos/core/datos/Traslado.java:240`.

Recuperación explica la consecuencia de empezar de cero, permite salir y devuelve el foco al campo cuando la confirmación es incorrecta. Contrasté los textos con las tres capturas de G1a. La revisión fue de solo lectura, sin una nueva ejecución de Maven. `src/main/resources/com/pos/vistas/login/recuperacion.fxml:36`, `src/main/java/com/pos/modulos/login/RecuperacionController.java:44`.