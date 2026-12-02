# Respuesta de Opus · Sección E2 · ronda 4 (verificación)

Sonnet aprobó (BAJA aplicadas). Sol pidió cambios; corregidos. Suite: 203 pruebas.

1. **[ALTA] Reemplazo deducido con `Files.exists` tras el selector** → **OKZO nunca sobrescribe**: si el nombre
   existe (aunque el sistema haya preguntado), queda «nombre (2).xlsx» y el aviso lo dice. Prueba
   `okzoNuncaSobrescribeAunqueElArchivoYaExistieraAlElegirlo`.
2. **[ALTA] Respaldo sin enlaces con `move` no atómico** → sin enlaces, el archivo se crea con `CREATE_NEW`
   (exclusivo, falla de un solo paso si existe) y se copia ahí el libro; si la copia falla, se borra el nuestro.
3. **[ALTA] Código de fórmula y código de puros ceros** → el formato de la celda se aplica al número guardado
   (`formatRawCellContents`, también para resultados de fórmulas) y se compara numéricamente ("00000" se conserva).
   Prueba `unCodigoDeFormulaConFormatoYUnoDePurosCerosSeRespetan`.
4. **[MEDIA] «Cerrar sesión» esperando operaciones de disco** → dentro del candado queda un solo intento de publicar;
   reintentos por colisión y permisos van fuera. Queda documentada la limitación de un disco sin enlaces muy lento
   (copiar un libro de pocos MB).
5. **[MEDIA] Un solo resultado pendiente; no se mostraba al volver de Apariencia** → todos los resultados pendientes
   se guardan en orden y se muestran cada vez que la sección vuelve a la pantalla (listener de escena: cubre otra
   sección y Apariencia), después de la recarga.
