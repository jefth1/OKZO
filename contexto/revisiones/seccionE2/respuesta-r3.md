# Respuesta de Opus · Sección E2 · ronda 3

Astra y Sonnet aprobaron (sus BAJA aplicadas). Sol pidió cambios; corregidos. Suite: 201 pruebas. Desde aquí,
rondas de verificación.

## Sol r3
1. **[ALTA] Publicar después de cerrar sesión** → la publicación corre dentro de `Sesion.siSigueVigente(id, paso)`,
   sincronizado con `iniciar`/`cerrar`: solo publica si la sesión sigue siendo la que lo pidió, y cerrar sesión espera
   ese instante. Si ya no está: «Cancelada» en la bitácora, sin archivo. Prueba `elPasoFinalSoloOcurreConLaMismaSesion`.
2. **[ALTA] Reemplazar un nombre libre / carrera entre exportaciones** → `reemplazar` solo si el archivo existía al
   elegirlo; sin reemplazo se publica con un enlace duro (falla de un solo paso si el nombre ya existe) y luego se
   suelta el temporal; en discos sin enlaces, mover sin reemplazar. Prueba
   `unNombreLibreAlElegirNoReemplazaSiAparecioAntesDeGuardar`.
3. **[ALTA] Códigos con ceros por formato** → la columna de código usa lo que Excel muestra si son ceros a la
   izquierda ("00123"); si el nombre del archivo difiere del producto del código, el detalle lo dice; en altas se
   muestra el código leído. Prueba `unCodigoConCerosPorFormatoNoSeRecorta`.
4. **[MEDIA] Costo cambiado entre vista previa y confirmación** → `Renglon.costoPrevio` se compara al importar.
   Prueba `siOtraVentanaCambiaElCostoDespuesDeLaVistaPreviaNoSeImporta`.
5. **[MEDIA] Aviso de exportación perdido al cambiar de sección** → si la sección no se ve al terminar, el resultado
   se guarda y el panel lo muestra después de `alMostrar()`.

## Astra r3 (BAJA)
- Plurales: "Se exportó 1 ticket" / "Se exportaron 2 tickets" (igual productos y turnos).
