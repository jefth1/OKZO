VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] [contexto/05-modulos.md:359](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:359) — La regla de recuperación también abarca una actualización interrumpida antes de publicar `datos/okzo.db`. En ese punto la base antigua sigue intacta y sin marca, por lo que el caso tampoco cumple ninguna de las dos condiciones de reintento. La misma regla se solapa con el primer arranque de una instalación limpia, donde todavía no existe la base nueva. [contexto/05-modulos.md:342](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:342) · [contexto/05-modulos.md:352](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:352) · [contexto/05-modulos.md:367](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:367)  
   Por qué importa: Una tienda puede quedar en recuperación aunque sus datos sigan íntegros en la ruta antigua. El plan tampoco fija cuándo una instalación limpia debe abrir el asistente sin pedir «EMPEZAR DE CERO».  
   Sugerencia: Definir el orden de las decisiones de arranque. Si se verifica una base antigua intacta, sin marca y pendiente de su primer traslado, iniciar o reintentar el traslado bajo el candado. Si se verifica una instalación nueva, abrir el asistente. Si hay evidencia de una instalación previa y falta la base vigente, conservar la recuperación autenticada. Verificar los tres casos, incluida una interrupción antes de publicar la copia.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

- La marca de instalación limpia con `version_esquema = 8` corrige el primer hallazgo. Comprobé en SQLite en memoria que la lógica de la 1.0.0 deja cero migraciones pendientes y que la consulta de arranque falla al faltar `tienda`, antes de elegir el asistente. [contexto/05-modulos.md:367](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:367) · [Migraciones.java:46](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/db/Migraciones.java:46) · [TiendaDAOSQLite.java:18](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/dao/TiendaDAOSQLite.java:18) · [MainApp.java:38](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/app/MainApp.java:38)
- El plan sincroniza `~/.okzo` antes de marcar el traslado cuando acaba de crear `datos/`. Para deshacer el renombrado, ahora exige la marca, `traslado-en-curso` y tablas `_trasladada` con datos. La sola ausencia de la base vigente ya no dispara esa reversión. [contexto/05-modulos.md:344](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:344) · [contexto/05-modulos.md:356](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:356)