VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] [contexto/05-modulos.md:366](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:366) — Si falta la base vigente y queda una base legible de la 1.0.0 sin marca, la regla 3 la traslada automáticamente aunque haya respaldos o `restauraciones.log`. Por el orden de evaluación, esas señales de una instalación previa nunca llegan a la regla 5. [contexto/05-modulos.md:352](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:352) · [contexto/05-modulos.md:372](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:372)  
   Por qué importa: Caja podría volver a operar con datos ajenos o anteriores. Si el portable solo creó el esquema, la base trasladada cumple la condición del asistente inicial y permite registrar un jefe sin pasar por recuperación. Verifiqué en SQLite en memoria que las migraciones V1–V8 producen una base íntegra, sin marca, tienda ni jefe. [ConfiguracionService.java:38](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/ConfiguracionService.java:38)  
   Sugerencia: En ausencia de base vigente y de `traslado-en-curso`, dar prioridad a la recuperación autenticada si hay respaldos, registros u otra evidencia de uso previo de la 1.0.1. Probar esa combinación con una base sin marca creada por el portable.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

El orden resuelve los dos casos concretos de la ronda 7. Una interrupción antes de publicar la copia permite retomar el traslado, incluso si ocurrió antes de escribir `traslado-en-curso`. Una instalación limpia sin rastros previos abre el asistente directamente. [contexto/05-modulos.md:355](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:355) · [contexto/05-modulos.md:366](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:366) · [contexto/05-modulos.md:368](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:368)