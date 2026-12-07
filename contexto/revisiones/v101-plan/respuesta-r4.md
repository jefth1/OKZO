# Respuesta de Opus · Plan 1.0.1 · ronda 4

1. Traslado no recuperable → ahora la base vieja **nunca se suelta**: tras comprobar que está libre (cambio a DELETE),
   la conexión pasa a `locking_mode=EXCLUSIVE` y escribe, así SQLite retiene el bloqueo exclusivo (una 1.0.0 inactiva
   que reconecte recibe «ocupada»). Copia + verificación + publicación en `datos/`, y luego **una sola transacción** en
   la base vieja anota el traslado y renombra sus tablas (`_trasladada`): una 1.0.0 posterior falla sin crear una tienda
   vacía. Interrupción antes de esa transacción: la base vieja es la verdad, la copia se aparta y se repite. Pruebas con
   el portable abierto e inactivo y con interrupción entre pasos.
2. Folios → **decisión del dueño (2026-12-06):** se conserva el folio numérico y la serie nueva al recuperar; restaurar
   el mismo respaldo en dos computadoras que venden a la vez es una limitación documentada (la tienda tiene una sola
   caja). La devolución muestra fecha, cajero y total antes de devolver. No se reabre.

Choque de ruta: `contexto/02-arquitectura.md` ya documenta `~/.okzo/datos/okzo.db` desde la 1.0.1.
