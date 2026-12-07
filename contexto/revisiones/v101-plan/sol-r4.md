VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] [contexto/05-modulos.md:338](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:338) — El cambio a `DELETE` comprueba que la base está libre en ese instante. La 1.0.0 abre conexiones por operación, así que una ventana inactiva puede pasar esa comprobación y volver a abrir la base. Además, mover el archivo y colocar el marcador son pasos separados. [ConexionBD.java:44](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/db/ConexionBD.java:44)  
   Por qué importa: Una interrupción entre ambos pasos deja libre la ruta antigua y la 1.0.0 puede inicializar allí una tienda vacía, separada de la base trasladada.  
   Sugerencia: Definir una transición recuperable que mantenga el acceso exclusivo desde el respaldo final hasta que la ruta antigua quede bloqueada. Probar con el portable abierto e inactivo y con una interrupción entre el traslado y el marcador.

2. [ALTA] [contexto/05-modulos.md:378](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:378) — El siguiente millón se deriva del respaldo. Si una recuperación desde el folio 4521 ya emitió el 1000001 y después se vuelve a restaurar ese mismo respaldo en otro equipo, el plan vuelve a asignar 1000001. El límite de 999,999 folios por serie tampoco protege frente a una base perdida que seguía en 1.0.0, donde el asignador usa `MAX(folio) + 1` sin ese límite. [VentaDAOSQLite.java:161](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/dao/VentaDAOSQLite.java:161)  
   Por qué importa: Devoluciones busca por folio. Un número repetido puede llevar al cajero a una venta distinta de la que presenta el cliente. [DevolucionService.java:53](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/DevolucionService.java:53)  
   Sugerencia: Reservar una serie por recuperación mediante un registro que sobreviva a la pérdida del equipo, e incluirla en el identificador mostrado y buscado en devoluciones. Mantener identificables los folios históricos de la 1.0.0.

## Choques con el resto del proyecto

La arquitectura documenta `~/.okzo/okzo.db` como ruta operativa. El plan la reserva para el marcador de incompatibilidad y cambia la ruta activa a `~/.okzo/datos/okzo.db`. [contexto/02-arquitectura.md:5](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/02-arquitectura.md:5) · [contexto/05-modulos.md:336](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:336)

## Lo que está bien

- La copia 1.0.0 conserva el identificador de la tienda vigente tras confirmar la restauración. [contexto/05-modulos.md:375](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:375)
- La existencia inicial queda pendiente hasta aprobar la unidad. Si esta cambia, se revisan cantidad y costo antes de registrar el primer movimiento. [contexto/05-modulos.md:435](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:435)
- El aviso de respaldo describe los hashes de PIN y contraseñas y explica quién puede copiar el archivo. [contexto/05-modulos.md:356](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:356)