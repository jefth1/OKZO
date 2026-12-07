VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] [Traslado.java:265](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:265) — En la fase `borrando`, el tamaño registrado para la base puede ser negativo. La comprobación usa el mismo valor para indicar que falta el archivo de destino.  
   Por qué importa: Un registro inválido puede hacer que una copia ausente se dé por completa y que el arranque borre la base original y su WAL. [Traslado.java:285](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:285)  
   Sugerencia: Rechazar tamaños negativos para la base, admitir el valor de ausencia solo para el WAL y exigir que la copia de la base exista como archivo regular antes de borrar.

2. [ALTA] [Traslado.java:259](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:259) — En la fase `copiando`, la validación del destino permite que el registro apunte al propio directorio de datos. La limpieza borra la base y el WAL que encuentra ahí antes de comprobar si puede retirar la carpeta. [Traslado.java:314](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:314)  
   Por qué importa: Al reanudar un registro inválido, la limpieza puede eliminar el original cuando la copia todavía estaba incompleta.  
   Sugerencia: Validar que el destino sea un subdirectorio directo con el nombre esperado para ese intento y rechazar alias y enlaces simbólicos antes de borrar cualquier archivo.

## Choques con el resto del proyecto

El arranque seguro exige conservar el original durante `copiando` y detenerse sin tocar archivos ante un registro inválido. Ambos casos incumplen esa garantía. [05-modulos.md:519](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:519)

## Lo que está bien

Las dos rutas de traslado revisan bloqueo, acceso y versión del temporal antes de apartarlo. Con un registro válido, la reanudación también conserva el original cuando falta el WAL de la copia. Verificación por lectura de código y pruebas, sin ejecutar Maven. [Arranque.java:152](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Arranque.java:152) · [Arranque.java:188](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Arranque.java:188) · [ArranqueTest.java:538](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/core/datos/ArranqueTest.java:538)