VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `V8__ley_seca_disparadores.sql:8`, `V8__ley_seca_disparadores.sql:13`, `Migraciones.java:46` — Una base que aplicó V7 por primera vez con `2a2f022` ya tiene ambos disparadores (`2a2f022:V7__ley_seca_revision.sql:12` y `:17`). V8 intenta crearlos con los mismos nombres. En SQLite en memoria, la actualización falló con `trigger ley_seca_revision_alta already exists` y la base quedó en versión 7.  
   Por qué importa: Las bases creadas o actualizadas desde V6 con `2a2f022` quedan bloqueadas al intentar migrar a V8.  
   Sugerencia: Usar `CREATE TRIGGER IF NOT EXISTS` para ambos disparadores, cuyas definiciones coinciden con las de `2a2f022`, y agregar a `MigracionesTest.java:77` un caso que parta de V7 con los disparadores ya instalados.

## Choques con el resto del proyecto

La actualización falla para una de las dos variantes de V7, en contra de la regla de actualización de esquemas de `contexto/05-modulos.md:218`.

## Lo que está bien

V7 coincide exactamente con la de `f7dcadf`. Desde esa versión, comprobé en SQLite en memoria que la base pasa a V8 y renueva la revisión tanto al editar el motivo como al quitar y volver a registrar el día con el mismo motivo. La prueba de regresión cubre la instalación de ambos disparadores y la renovación al editar. `V7__ley_seca_revision.sql:7`, `V8__ley_seca_disparadores.sql:8`, `V8__ley_seca_disparadores.sql:13`, `MigracionesTest.java:77`. La comprobación ejecutó el SQL de los commits en memoria. Maven quedó sin ejecutar.