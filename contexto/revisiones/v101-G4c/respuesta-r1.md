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

## Respuesta a Astra y Sol (r1)
- **[ALTA] La prueba de arranque podía sobrescribir un archivo:** corregido.
  - El resultado se crea con `CREATE_NEW` y nunca sobrescribe.
  - Si el archivo ya existe o no se puede escribir, lo dice en la consola y sale con 4.
  - La guardia de `.okzo` y `-Dokzo.db` sigue antes de todo.
- **[ALTA] El README mandaba borrar `.okzo` y decía que la 1.0.0 protege bases nuevas:** corregido. Ahora pide cambiar
  el nombre de la carpeta, sin borrarla, y advierte que la 1.0.0 no tiene esa protección, así que solo debe recibir la
  copia «antes-de-actualizar».
- **[Sol ALTA] Volver a la 1.0.0 repetiría folios:** documentado. El regreso solo es posible si todavía no se vendió
  con la 1.0.1; si ya hubo ventas, se sigue con la 1.0.1 y se pide ayuda antes de reabrir Caja con otra versión. Lo
  dicen el README y las notas.
- **[MEDIA] «Respaldar ahora» no guarda en la USB:** corregido. El README y las notas dicen «Respaldar en otra
  carpeta…».
- **[Astra MEDIA] Las capturas iban al Release:** corregido. `download-artifact` usa `pattern: okzo-*`.
- **[MEDIA] No se exigía el código de salida:** corregido.
  - Linux ya no usa `|| true` y exige código 0, con `timeout -k 10 120`.
  - Windows exige `$p.ExitCode -eq 0`.
  - Los dos exigen además el archivo con «OK CONFIGURACION_INICIAL».
- **[Sol MEDIA] La etiqueta se resolvía varias veces:** corregido.
  - Un job `version` resuelve `refs/tags/<etiqueta>` una vez y comprueba la versión del pom.
  - Las pruebas, los paquetes y la publicación usan ese mismo SHA.
  - Al publicar se verifica que la etiqueta siga en ese commit, con `--verify-tag`.
- **[Sol BAJA] `JAVA_TOOL_OPTIONS` sin comillas en Windows:** corregido; la opción va entre comillas.
- **[Sol MEDIA] Las notas no mencionaban el horario de alcohol:** corregido. Dicen que hay que confirmarlo en
  Configuración → Venta de alcohol.
