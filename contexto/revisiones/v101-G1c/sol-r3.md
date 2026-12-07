VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `core/datos/Restauracion.java:253`, `:258` y `:339` — En Linux, `Files.copy` abre y cierra un descriptor de la base vigente mientras SQLite la tiene en exclusiva. Ese cierre libera los bloqueos POSIX del proceso antes del reemplazo, aunque la conexión SQLite siga abierta. [Documentación de SQLite sobre bloqueos POSIX](https://www.sqlite.org/howtocorrupt.html#_posix_advisory_locks_canceled_by_a_separate_thread_doing_close_)

   Por qué importa: otro proceso puede escribir después de que se guardó la base anterior y antes de que se instale la restaurada. Esos movimientos pueden quedar fuera de ambas copias.

   Sugerencia: copiar la base mediante SQLite, conservando la exclusividad hasta el reemplazo. Verificar que un segundo proceso siga sin poder escribir después de terminar la copia y antes de mover la restaurada.

2. [ALTA] `core/datos/Restauracion.java:248`, `:252`, `:268` y `:290` — El instalador inspecciona dos veces la base vigente. Si la primera lectura permite seguir y la segunda encuentra la base bloqueada o sin acceso, el resultado de la segunda cae en la rama de base dañada y puede llegar al reemplazo.

   Por qué importa: un cambio de estado entre ambas lecturas puede hacer que OKZO sustituya una base que debía dejar intacta y mostrar como ocupada o inaccesible.

   Sugerencia: decidir a partir de un solo resultado explícito. Aplazar ante bloqueo, falta de acceso o versión más nueva y reservar la rama de apartado sin conexión para `ILEGIBLE`.

3. [ALTA] `core/datos/Restauracion.java:334`, `:360` y `:465` — El apartado y el reemplazo omiten el diario de reversión `-journal`. El código conserva `-wal` y `-shm`, pero deja el `-journal` de la base anterior junto a la recién instalada. [Documentación de SQLite sobre diarios de otra base](https://www.sqlite.org/howtocorrupt.html#_mispairing_database_files_and_hot_journals)

   Por qué importa: tras una interrupción con el diario en modo `DELETE`, SQLite puede intentar aplicar a la restaurada un diario que pertenece a la base anterior. La copia anterior también queda archivada sin su diario de recuperación.

   Sugerencia: conservar el `-journal` con la base anterior y separarlo de la ruta vigente antes del reemplazo, con un paso que pueda reanudarse tras una interrupción.

4. [ALTA] `app/PuestaEnMarcha.java:43`, `:54` y `core/datos/Restauracion.java:91`, `:240`, `:362` — Con `-Dokzo.db`, dos archivos de base en la misma carpeta tienen candados distintos, pero comparten la marca y la copia pendiente. La marca valida la huella de la copia sin vincularla al archivo de destino.

   Por qué importa: al abrir la segunda base, OKZO puede instalar en ella una restauración confirmada para la primera. Se omiten la comprobación de tienda y la autorización del jefe de la base que termina reemplazada.

   Sugerencia: vincular la restauración pendiente a la ruta de destino y usar nombres específicos de esa base para la marca, la copia y sus temporales.

5. [MEDIA] `app/PuestaEnMarcha.java:208`, `modulos/login/ConfiguracionInicialController.java:47` y `vistas/login/configuracion-inicial.fxml:40` — Si falla la instalación de un respaldo elegido desde Configuración inicial, OKZO vuelve al formulario de alta sin mostrar el resultado. El aviso se consume en el login o en Recuperación.

   Por qué importa: el jefe puede empezar una tienda vacía antes de enterarse de que la restauración falló y de que puede elegir otro respaldo.

   Sugerencia: mostrar el aviso al volver a Configuración inicial, junto a «Restaurar un respaldo…».

## Choques con el resto del proyecto

Los hallazgos 1 a 3 afectan la sustitución recuperable de G1.5 y la obligación de aplazar si la base vigente está ocupada o inaccesible. El hallazgo 4 afecta el rechazo de respaldos de otra tienda. `contexto/05-modulos.md:411`, `:414` y `:658`.

## Lo que está bien

El arranque comprueba la huella de la copia antes de instalarla y exige que coincida con la base vigente si la copia pendiente ya no está. El servicio exige la contraseña del jefe y el corte desde Configuración. Para respaldos de 1.0.0 con nombre distinto, la confirmación muestra ambos nombres y pide escribir el de la tienda vigente. «Volver» devuelve el foco al botón de Respaldos del panel. `core/datos/Restauracion.java:240`, `:276`, `core/service/RestauracionService.java:271`, `:401` y `app/Navegador.java:119`.

Revisión estática del código y las capturas. Los informes existentes de Surefire registran 22 pruebas de restauración, 6 de migraciones y 22 de vistas sin fallos. No ejecuté Maven ni modifiqué archivos.