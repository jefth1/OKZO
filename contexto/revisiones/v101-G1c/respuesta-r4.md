# Respuesta de Opus · G1c · ronda 4 (verificación)

Sonnet aprobó la ronda 4. Corregí los dos hallazgos de Sol. La suite completa pasa; `RestauracionServiceTest` tiene
26 pruebas.

## Sol
1. **`caja` y `caja.db` compartían marca, y la marca no estaba vinculada a su destino.**
   - Los archivos de restauración ahora viven en una **carpeta privada por base**, con el nombre completo de la base:
     `Restauracion.carpetaRestauracion(base)` = `.<base>.restauracion/`, junto a la base y en el mismo sistema de
     archivos. Por ejemplo, `.caja.restauracion/` y `.caja.db.restauracion/`.
   - Dentro van `pendiente.db`, `marca`, `marca.tmp` y los temporales `preparando-<uuid>.tmp`. Los crea
     `nuevoTemporal`, que usa `RestauracionService.preparar`.
   - La marca anota `destino=<nombre de la base>`, y se comprueba antes de instalar. Una marca de otra base no instala
     nada: la copia se aparta como fallida y la base no cambia.
   - Pruebas: `cajaYCajaDbNoCompartenRestauracionYLaLimpiezaNoTocaVecinos` y `unaMarcaDeOtraBaseNoSeInstala`.
2. **La limpieza podía borrar archivos vecinos.**
   - La limpieza solo actúa dentro de la carpeta privada de la base: los temporales `preparando-*`, `marca.tmp` y un
     `pendiente.db` sin marca. Fuera de esa carpeta no borra nada.
   - La copia fallida sigue visible junto a la base, como `okzo.db.restauracion-fallida-<fecha>.db`, y nunca se borra.
   - La misma prueba comprueba que `caja-restauracion-pendiente.db` y `.caja-restauracion-historico.db` se conservan.
   - Además, ahora se sincronizan la carpeta privada y la carpeta de la base al mover la copia y al quitar la marca.
