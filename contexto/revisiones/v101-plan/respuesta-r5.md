# Respuesta de Opus · Plan 1.0.1 · ronda 5

1. Persistencia antes de la marca → la copia se sincroniza, se publica y se **sincroniza la carpeta `datos/`** antes de
   la transacción que marca la base vieja. Si al arrancar hay marca y falta la base nueva: recuperación (se deshace el
   renombrado en una transacción y se repite el traslado; nada se borra).
2. Distinguir traslado interrumpido de base vigente → `datos/traslado-en-curso` con un identificador al azar, grabado
   también en la copia (`traslado_origen`). Solo con base vieja sin marca + archivo en curso + copia con el mismo
   identificador se aparta la copia. `datos/okzo.db` sin archivo en curso es la vigente. Una base sin marca en la ruta
   vieja creada luego por un portable: sin jefe se marca; con datos no se toca, se anota y el jefe ve un aviso. La
   instalación nueva deja una base marcada en la ruta vieja. Pruebas: portable abierto e inactivo, portable abierto
   después de instalar la 1.0.1 (limpia y actualizada), interrupción entre cada paso.

Choque: `contexto/02-arquitectura.md` (Distribución) ya dice `~/.okzo/datos/okzo.db` desde la 1.0.1.
