VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] [Traslado.java:248](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:248) — Al reanudar la fase `borrando`, basta con que exista el `.db` de destino para eliminar el original y su WAL.  
   Por qué importa: Si el `.db` apartado existe pero falta su WAL, el arranque elimina el WAL original y puede perder ventas confirmadas que aún estaban en él. La prueba actual cubre la ausencia del `.db`. [ArranqueTest.java:559](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/core/datos/ArranqueTest.java:559)  
   Sugerencia: Registrar qué archivos componen la copia y verificar el conjunto antes de borrar. Agregar el caso con `.db` de destino presente, WAL de destino ausente y WAL original intacto.

2. [ALTA] [Arranque.java:183](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Arranque.java:183) — La inspección del temporal solo frena el reintento si encuentra un identificador distinto. Un temporal bloqueado o de una versión posterior también puede llegar a `apartar`.  
   Por qué importa: El apartado copia archivos directamente y después borra el original. Puede retirar un temporal de versión posterior o copiar una base y un WAL que otra conexión todavía está modificando. [InspectorBase.java:101](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/InspectorBase.java:101) · [Traslado.java:74](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:74) · [Traslado.java:210](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:210)  
   Sugerencia: Aplicar al temporal las comprobaciones de bloqueo, acceso y versión antes de apartarlo. Conservar el temporal y el identificador del traslado cuando alguna impida continuar.

3. [ALTA] [Traslado.java:243](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:243) — Al reanudar la fase `copiando`, el arranque borra los archivos de destino aunque la copia haya fallado porque uno de esos nombres ya estaba ocupado.  
   Por qué importa: Si aparece un archivo entre la elección del nombre y `Files.copy`, la copia falla y deja el registro en `copiando`. El siguiente arranque borra el archivo que provocó el conflicto. [Traslado.java:204](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:204) · [Traslado.java:214](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:214)  
   Sugerencia: Crear las copias parciales en un directorio reservado exclusivamente para el intento. Ante un conflicto en el destino final, conservar ambos conjuntos y el registro.

## Choques con el resto del proyecto

El arranque seguro exige preservar los archivos ante un bloqueo, falta de acceso o versión posterior, y detener el borrado si falta parte de la copia. Los casos anteriores permiten modificar archivos antes de cumplir esas condiciones. [05-modulos.md:512](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:512) · [05-modulos.md:519](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:519)

## Lo que está bien

La marca `traslado` ya no exime a la vigente de tener sus tablas de operación. El temporal del mismo intento se aparta antes de sustituir el identificador. Ambas correcciones tienen pruebas dedicadas. Verificación estática de solo lectura, sin ejecutar Maven. [InspectorBase.java:105](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/InspectorBase.java:105) · [ArranqueTest.java:596](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/core/datos/ArranqueTest.java:596) · [ArranqueTest.java:608](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/core/datos/ArranqueTest.java:608)