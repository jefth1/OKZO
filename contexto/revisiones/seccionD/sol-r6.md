VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `Migraciones.java:30`, `Migraciones.java:50`, `V7__ley_seca_revision.sql:12` — La corrección queda incompleta para las bases que ya aplicaron V7 en `f7dcadf`. Al actualizar a `2a2f022`, el esquema sigue en versión 7 y el migrador omite el script que ahora crea los disparadores.  
   Por qué importa: En esas bases, las escrituras de una instancia anterior a V7 todavía pueden dejar intacta la revisión. Comparar también el motivo protege cuando el texto vigente es distinto, pero una confirmación anterior todavía puede quitar un día que se volvió a registrar con el mismo motivo. Eso levanta el bloqueo de ley seca en Caja. `f7dcadf^:ReglaAlcoholDAOSQLite.java:79`, `TiendaService.java:159`, `TiendaService.java:164`.  
   Sugerencia: Mantener V7 como estaba en `f7dcadf` y crear los dos disparadores en V8. Verificar la actualización desde una base que ya tenga aplicada la V7 original.

## Choques con el resto del proyecto

`contexto/02-arquitectura.md:35` exige una migración nueva por cada cambio de esquema. En las bases que ya estaban en V7 queda incumplida la renovación de la revisión en cada alta o edición prevista en `contexto/05-modulos.md:214`.

## Lo que está bien

Cuando se aplica la V7 de `2a2f022`, el migrador agrupa cada `CREATE TRIGGER` hasta `END;` y los disparadores cubren altas y ediciones del motivo. El servicio compara la revisión y el motivo dentro de la misma transacción que autoriza, elimina y registra el cambio. `Migraciones.java:76`, `V7__ley_seca_revision.sql:12`, `V7__ley_seca_revision.sql:17`, `TiendaService.java:153`.

Revisión estática del commit. No ejecuté Maven.