# Respuesta de Opus · Sección E2 · ronda 2

Los tres pidieron cambios; todos corregidos. Suite: 197 pruebas.

## Sol r2
1. **[ALTA] Archivo publicado antes del commit; temporal con 644** → tres pasos: temporal **privado**; se confirma
   «Iniciada» en la bitácora (con el jefe y su sesión vigentes; si no se anota, no se publica); se publica y se anota
   «Lista»/«Fallida». Si solo falla anotar el final, el aviso lo dice. Los 644 se ponen al archivo ya publicado.
2. **[ALTA] Trabajo en segundo plano sin vínculo a su sesión** → `Permisos.enSesion(id, trabajo)`: toda comprobación
   de permisos dentro del trabajo exige que la sesión siga siendo la que lo pidió; `Sesion` con campos volatile.
   Prueba `unTrabajoDeOtraSesionNoPublicaNada`.
3. **[ALTA] Nombre alternativo resuelto en el selector** → `Destino(ruta, reemplazar)`: un nombre que OKZO armó se
   publica sin reemplazar y la colisión se resuelve al publicar («(2)», «(3)»…). Prueba
   `agregarLaExtensionNuncaReemplazaUnArchivoQueNoSeEligio` (publica y el archivo del jefe sigue intacto).
4. **[ALTA] Cambio de unidad entre vista previa y confirmación** → `Renglon.unidad` y comparación al importar. Prueba
   `siCambiaLaUnidadDelProductoDespuesDeLaVistaPreviaNoSeImporta`.
5. **[ALTA] Columnas repetidas** → error antes de procesar: "La columna «Alcohol» aparece dos veces…". Prueba
   `unaColumnaRepetidaSeRechaza`.
6. **[MEDIA] Reporte/periodo leído en segundo plano** → se captura al pulsar y se pasa al trabajo.
7. **[MEDIA] Costo 0 mostrado como cambio** → 0 = no se sabe; el detalle dice "Costo 0: se conserva el del producto
   ($X)". Prueba `unCostoDeCeroNoPrometeCambiarElCosto`.
8. **[MEDIA] «Importando…» tras una falla** → se restauran los conteos de la vista previa.

## Astra r2
1. **«Importando…» tras una falla técnica** → igual que Sol 8.
2. **Nombre del producto en el detalle** → "Fila 4 · Atún en agua 140 g · Error: …".

## Sonnet r2
- MEDIA: temporal sin borrar si falla la escritura; chmod que tumba la exportación en USB/red → `prepararTemporal`
  borra el temporal si falla; los permisos se ponen después de publicar y su falla no es fatal.
- BAJA: `SegundoPlano` atrapa también `Error`; `Sesion` volatile; captura del reporte al pulsar; "(celda con error)"
  en lugar del marcador interno.
