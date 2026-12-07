VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] El plan da por válida la copia publicada si encuentra la marca de traslado. Falta garantizar que el archivo y su nombre definitivo queden persistidos antes de confirmar el renombrado de las tablas antiguas. [contexto/05-modulos.md:342](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:342)  
   Por qué importa: Tras un apagón puede sobrevivir la marca y faltar `datos/okzo.db`. En Linux, sincronizar el archivo por sí solo no garantiza que se haya guardado su entrada en el directorio. [Manual de `fsync`](https://man7.org/linux/man-pages/man2/fsync.2.html#DESCRIPTION)  
   Sugerencia: Asegurar la persistencia de la copia y de su publicación antes de confirmar la marca. Si al arrancar hay marca y falta la base nueva, entrar en recuperación y conservar la base antigua.

2. [ALTA] El plan no define cómo distinguir una copia de un traslado interrumpido de una base 1.0.1 que ya está en uso. Tras una instalación limpia de la 1.0.1, abrir el portable 1.0.0 puede crear la base antigua sin marca antes incluso de mostrar la configuración inicial. [contexto/05-modulos.md:349](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:349) · [ConexionBD.java:44](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/db/ConexionBD.java:44) · [MainApp.java:35](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/app/MainApp.java:35) · [Contenedor.java:69](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/app/Contenedor.java:69)  
   Por qué importa: Si el siguiente arranque aplica la regla de reintento a ese par de archivos, puede apartar la base con las ventas vigentes y reemplazarla por la base vacía del portable.  
   Sugerencia: Registrar qué copia pertenece al traslado antes de publicarla y exigir esa evidencia para apartarla automáticamente. Probar el arranque de la 1.0.1 con una base vigente después de abrir el portable 1.0.0.

## Choques con el resto del proyecto

La sección de distribución aún indica que una instalación nueva crea la base en `~/.okzo/okzo.db`. El plan reserva esa ruta para la base antigua y usa `~/.okzo/datos/okzo.db` como ruta operativa. [contexto/02-arquitectura.md:73](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/02-arquitectura.md:73) · [contexto/05-modulos.md:336](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:336)

## Lo que está bien

El plan corrige la ventana del hallazgo 1 de la ronda 4. Mantiene el bloqueo exclusivo desde antes de copiar hasta confirmar, en una sola transacción, la marca y el renombrado de las tablas. La ruta antigua permanece ocupada durante el traslado y el plan contempla probarlo con el portable abierto e inactivo. Verificación estática del plan frente al código de la 1.0.0. [contexto/05-modulos.md:340](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:340) · [contexto/05-modulos.md:351](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/contexto/05-modulos.md:351) · [SQLite `locking_mode`](https://sqlite.org/pragma.html#pragma_locking_mode)