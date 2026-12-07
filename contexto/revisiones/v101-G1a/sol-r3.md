VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] [Traslado.java:250](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:250) — El apartado mueve los archivos uno por uno y puede descubrir que el destino de la base está ocupado después de haber movido su WAL.  
   Por qué importa: El registro se conserva, pero el WAL puede quedar junto a otra base. Si contenía ventas pendientes de volcar al `.db`, la base de origen queda separada de esos cambios. La prueba de destino ocupado solo comprueba que sigan presentes la base y el registro. [ArranqueTest.java:543](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/core/datos/ArranqueTest.java:543)  
   Sugerencia: Comprobar los conflictos de la base, el WAL y el SHM antes del primer movimiento o borrado. Agregar a esa prueba un WAL en origen y verificar que permanezca ahí.

2. [ALTA] [Arranque.java:134](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Arranque.java:134) — El arranque completa el apartado tras inspeccionar la vieja y la vigente, aunque el registro puede señalar al temporal como origen.  
   Por qué importa: OKZO puede mover un temporal bloqueado, sin acceso de lectura o de una versión posterior sin comprobar su estado. En un apartado de la vigente interrumpido después de mover el WAL, la inspección tampoco ve los cambios que sigan en ese WAL. La prueba de versión posterior cubre la vigente con el apartado aún sin ejecutar. [Traslado.java:216](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:216) · [ArranqueTest.java:529](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/core/datos/ArranqueTest.java:529)  
   Sugerencia: Validar el origen que identifica el registro y comprobar el estado y la versión del conjunto, incluido el WAL si ya se movió, antes de continuar. Si no se puede comprobar, conservar el registro y los archivos en su sitio.

3. [ALTA] [InspectorBase.java:108](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/InspectorBase.java:108) — La tabla `traslado` exime de verificar las tablas de operación, incluso cuando el archivo se usa como vigente.  
   Por qué importa: Si se coloca la base vieja marcada en la ruta vigente al recuperar los datos, el arranque la declara lista aunque sus tablas de operación sigan renombradas. La apertura normal falla al consultar `usuarios`, fuera de la pantalla de Recuperación. [Arranque.java:211](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Arranque.java:211) · [PuestaEnMarcha.java:120](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/app/PuestaEnMarcha.java:120)  
   Sugerencia: Reservar la marca como evidencia de la base vieja. Exigir las tablas de operación al decidir si la vigente se puede abrir.

4. [MEDIA] [Traslado.java:72](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:72) — El reintento guarda un identificador nuevo antes de apartar el temporal que coincide con el identificador anterior.  
   Por qué importa: Un apagón entre esos pasos deja una copia legítima con el identificador anterior y un registro con el nuevo. En el siguiente arranque, la comprobación añadida en esta ronda interpreta la discrepancia como un traslado ajeno y envía a Recuperación aunque la base vieja siga intacta. [Arranque.java:183](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Arranque.java:183)  
   Sugerencia: Apartar y sincronizar el temporal antes de sustituir el identificador. Cubrir en `ArranqueTest` un segundo apagón durante el reintento.

## Choques con el resto del proyecto

Los hallazgos 1 y 2 incumplen las condiciones aprobadas para continuar un apartado. El 3 deja pasar una vigente sin sus tablas de operación. El 4 impide reanudar automáticamente una interrupción contemplada en el plan. [05-modulos.md:517](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:517) · [05-modulos.md:522](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:522) · [05-modulos.md:356](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:356)

## Lo que está bien

El apartado sincroniza la carpeta antes y después de retirar el registro, y la validación previa a publicar una copia exige que esté completa. Verificación de solo lectura, sin ejecutar Maven. [Traslado.java:237](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:237) · [Traslado.java:381](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/datos/Traslado.java:381)