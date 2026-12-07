# Respuesta de Opus · G1c · ronda 5 (verificación)

Sonnet aprobó la ronda 5. Corregí los tres hallazgos de Sol. La suite completa pasa; `RestauracionServiceTest` tiene
28 pruebas.

## Sol
1. **Carpeta privada como enlace.** `Restauracion.privadaSegura` sigue el patrón de `Traslado.esCarpetaPropia`:
   - Si la carpeta existe, debe ser un directorio sin seguir enlaces (no un enlace ni «otro», como una unión de NTFS) y
     su ruta real debe ser exactamente la esperada junto a la base.
   - La usan `nuevoTemporal` (preparar), `fijarPendiente` (publicar) e `instalarSiHay` (limpiar e instalar).
   - Si no pasa la comprobación: no se prepara (mensaje de error), no se limpia y no se instala nada.
   - `crearPrivada` solo se llama cuando la carpeta no existe.
   - Prueba: `siLaCarpetaDeRestauracionEsUnEnlaceNoSeSigueNiSeLimpia`. Los archivos ajenos se conservan.
2. **Destino con solo el nombre.**
   - La marca anota `destino=` con la ruta completa y real: la carpeta de la base resuelta con `toRealPath`, que
     existe aunque la base todavía no, más el nombre (`destinoDe`).
   - `instalarSiHay` lo compara con la base que se abre.
   - Prueba: `unaRestauracionCopiadaJuntoAOtraBaseDelMismoNombreNoSeInstala`. Con dos `okzo.db` en carpetas distintas,
     la carpeta de restauración copiada junto a b/ termina `FALLIDA` sin tocar b/, y en a/ sí se instala.
3. **Durabilidad de `okzo-reemplazada-*`.**
   - `nuevaCarpeta` sincroniza la carpeta de la base después de crear la carpeta apartada.
   - `guardarAparte` vuelve a sincronizarla, junto con la apartada, **antes** de publicar la fase `instalando`.
   - Si una sincronización falla, se lanza `IOException` antes de reemplazar: la base vigente queda intacta y la
     restauración sigue pendiente para el siguiente arranque.
