VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] [Traslado.java:265](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:265) — El segundo hallazgo de la ronda 5 sigue abierto en Windows. OpenJDK 25 acepta una unión de directorio NTFS (`junction`) como directorio incluso con `NOFOLLOW_LINKS`. La prueba agregada comprueba un enlace simbólico. [OpenJDK 25, `WindowsFileAttributes.java:391`](https://github.com/openjdk/jdk/blob/jdk-25-ga/src/java.base/windows/classes/sun/nio/fs/WindowsFileAttributes.java#L391-L411) · [ArranqueTest.java:595](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/core/datos/ArranqueTest.java:595)  
   Por qué importa: En `copiando`, si la unión apunta a la carpeta de datos, el borrado alcanza la base original y su WAL antes de verificar que haya una copia completa. [Traslado.java:270](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:270)  
   Sugerencia: Leer los atributos del destino con `NOFOLLOW_LINKS` y exigir `isDirectory()` y `!isOther()` antes de operar sobre sus archivos. Agregar una prueba de regresión con una unión NTFS en Windows.

## Choques con el resto del proyecto

La unión NTFS elude la garantía de usar una carpeta propia para el apartado y conservar el original durante `copiando`. [05-modulos.md:519](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:519)

## Lo que está bien

El primer hallazgo está corregido. Un tamaño negativo para la base se rechaza antes de borrar y, en `borrando`, la copia debe ser un archivo regular del tamaño registrado. El segundo cambio también bloquea `.` y `okzo.db` como destinos directos. Verificación por lectura de código, sin ejecutar las pruebas. [Traslado.java:247](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:247) · [Traslado.java:262](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:262) · [Traslado.java:282](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:282) · [Traslado.java:307](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:307)