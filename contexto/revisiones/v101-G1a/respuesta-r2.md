# Respuesta de Opus · G1a · ronda 2

Astra y Sonnet aprobaron. Cambios por Sol (todos aceptados) y por la nota BAJA de Sonnet. `ArranqueTest` 41/41 y suite
completa en verde.

## Sol
1. Apartado antes de la versión / versión perdida → `Arranque.decidir` revisa bloqueo, acceso y versión (`detener`)
   **antes** de completar un apartado; después de juntarlo vuelve a decidir. `InspectorBase`: con versión mayor a la
   conocida devuelve solo la versión, sin consultar tablas; si una consulta del esquema conocido falla, conserva la
   versión y marca `completa = false`. Prueba: `unApartadoPendienteNoMueveUnaBaseDeUnaVersionMasNueva`.
2. Tablas por versión → `Migraciones.tablasEsperadas(version)` sale de los propios scripts (crear, borrar, renombrar);
   `completa` exige todas. Se exige a la vigente, a la vieja que se traslada y a la copia antes de publicarla
   (`esCopiaValida`). Pruebas: `lasTablasEsperadasSalenDeLasMigraciones`, `unaBaseSinPagosNoSeAceptaNiSeTraslada`.
3. Registro del apartado → se retira solo tras sincronizar la carpeta con el conjunto movido, y se sincroniza otra vez;
   registro ilegible (o con rutas) o destino ya ocupado: se detiene con `IOException` (aviso de arranque) y el registro
   se queda. Un SHM o WAL vacío recreados en el origen al revisar la base se descartan; un WAL con datos es conflicto.
   Pruebas: `unApartadoConElDestinoOcupado…`, `unRegistroDeApartadoIlegibleNoSeBorra`, `unApartadoInterrumpido…`.
4. Temporal de otro traslado → antes de repetir se inspecciona el temporal; copia completa con otro identificador:
   recuperación, sin mover el temporal ni reescribir «en curso». Prueba: `unTemporalCompletoDeOtroTrasladoPideRecuperacion`.

## Sonnet (BAJA)
5. Vieja bloqueada o sin acceso con vigente sana → solo detiene si la vieja hace falta para decidir (sin vigente sana o
   con traslado en curso). Prueba: `unaViejaSinAccesoNoDetieneUnaVigenteSana`.
