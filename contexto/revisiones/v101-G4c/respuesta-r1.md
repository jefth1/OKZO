# Respuesta a Sonnet r1 · G4c

- **[MEDIA] El respaldo «antes-de-actualizar» rotaba:** corregido.
  - `rotar` solo cuenta los respaldos de corte, así que los de antes de actualizar (uno por actualización) no se borran
    nunca.
  - Prueba nueva: `RespaldoServiceTest.elRespaldoDeAntesDeActualizarNoRota` (32 cortes después, sigue).
  - El README dice que se use el más antiguo y que OKZO no los borra.
  - El Javadoc de la clase y `contexto/05-modulos.md` (G1b) quedaron al día.
- **[BAJA] La etiqueta no se comparaba con el pom:** corregido. El job de Linux comprueba que la etiqueta sea
  `v` + `project.version` antes de empaquetar, y `publicar` depende de él.
- **[BAJA] `-Dokzo.db` en la prueba de arranque:** corregido. La prueba también se niega si se eligió una base (FALLA,
  código 3).
- **[INFO] `timeout-minutes`:** agregado (30 en pruebas, Linux y Windows; 15 en publicar).
- **[INFO] `pruebas.yml` en main/master:** se deja así, porque esas ramas no reciben push directo; los pull requests a
  ellas sí corren las pruebas.
- **[INFO] Argumento de Windows sin comillas:** corregido, ahora va entre comillas.

## Tras la r2 (aprobado)
- **[BAJA] La tarjeta «Respaldos» de Configuración:** corregido. Ahora dice «después de cada corte (conserva las 30 más
  recientes) y antes de actualizarse (esas no se borran)».
- **[INFO] `Tipo.automatico()` sin uso en producción:** se deja. Lo usan las pruebas y describe el tipo.
