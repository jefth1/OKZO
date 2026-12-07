VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] La marca de una instalación limpia contiene solo la tabla `traslado`. La 1.0.0 crea `version_esquema` si falta, lee versión 0 y aplica V1–V8. Reproduje esa secuencia en SQLite en memoria y quedaron creadas las tablas de una tienda vacía. El arranque de la 1.0.0 lleva ese estado al asistente inicial. [contexto/05-modulos.md:361](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:361) · [Migraciones.java:46](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/db/Migraciones.java:46) · [MainApp.java:35](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/app/MainApp.java:35) · [ConfiguracionService.java:38](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/ConfiguracionService.java:38)  
   Por qué importa: El portable puede configurar otra tienda y registrar operaciones en paralelo. Como `traslado` sigue presente, tampoco se activa el aviso previsto para una base antigua sin marca. [contexto/05-modulos.md:357](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:357)  
   Sugerencia: Crear `traslado` y `version_esquema` con la versión 8 en una sola transacción, sin tablas operativas. Verificar con el portable 1.0.0 que el arranque falla antes del asistente y que no aparecen tablas operativas.

2. [ALTA] El paso 3 sincroniza `datos/` después de publicar `okzo.db`. Si `datos/` se acaba de crear, su propia entrada en `~/.okzo` también debe quedar persistida antes de confirmar la marca en la base antigua. [contexto/05-modulos.md:342](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:342) · [Manual de `fsync`](https://man7.org/linux/man-pages/man2/fsync.2.html#DESCRIPTION)  
   Por qué importa: Tras un apagón puede sobrevivir la marca de la base antigua y faltar el directorio completo, aun si se sincronizó `datos/`.  
   Sugerencia: Si el traslado crea `datos/`, sincronizar también `~/.okzo` antes de confirmar la marca. Incluir ese caso en las pruebas de interrupción.

3. [ALTA] La regla «base vieja con marca y sin `datos/okzo.db`» ordena deshacer el renombrado y repetir el traslado. La condición también se cumple si la base vigente desaparece después de operar en la 1.0.1 o si en la ruta antigua solo quedó la marca de una instalación limpia. [contexto/05-modulos.md:350](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:350) · [contexto/05-modulos.md:355](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:355) · [contexto/05-modulos.md:361](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:361)  
   Por qué importa: En el primer caso, la caja puede volver automáticamente al estado anterior a la actualización y omitir ventas y movimientos posteriores. En el segundo, la base marcada carece de tablas que recuperar.  
   Sugerencia: Repetir el traslado automáticamente solo si hay evidencia persistente de que quedó incompleto y la base antigua contiene los datos trasladados. En los demás casos, conservar los archivos y ofrecer la recuperación autenticada. [contexto/05-modulos.md:372](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:372)

## Choques con el resto del proyecto

Ninguno. La sección de distribución ya indica la ruta operativa de la 1.0.1. [contexto/02-arquitectura.md:73](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/02-arquitectura.md:73)

## Lo que está bien

- El identificador compartido por `traslado-en-curso` y `traslado_origen` impide que la sola aparición de una base antigua sin marca provoque que se aparte la base vigente. [contexto/05-modulos.md:352](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:352)
- El plan sincroniza la copia y su nombre definitivo dentro de `datos/` antes de confirmar el traslado en la base antigua. [contexto/05-modulos.md:343](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:343)