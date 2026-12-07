# Revisión de código · 1.0.1 · G1c · ronda 2 (Claude Sonnet)

Verifiqué leyendo `Restauracion.java` (fases, reserva, apartado de copia mala, temporales), `RestauracionService.java`
(`tomar`, `instalarAlAbrir`, bloqueo del jefe de la copia, folios), `Arranque.instalarRestauracion`, `PuestaEnMarcha` y
`RestaurarRespaldoController.restaurar/volver`. Mis 7 hallazgos de la ronda 1 quedaron corregidos y no encontré bugs nuevos que
pierdan datos o repitan folios.

## Correcciones verificadas
- R1-1 (doble envío): `trabajando` corta `restaurar`/`volver`/preparar, `ocupado` deshabilita campos, la contraseña se limpia y
  `tomar` (AtomicBoolean) impide dos confirmaciones sobre la misma copia. Correcto. `descartar` ignora una copia confirmándose.
- R1-2 (temporales): `borrarTemporales` corre al inicio de `instalarSiHay`, con el candado tomado. Correcto.
- R1-3 (arranque bloqueado): copia mala → marca `fase=fallida` publicada antes de mover, reanudable (`:204-210`), `anotarSinDetener`.
  Correcto. Un fallo de `anotar` ya no bloquea.
- R1-4/5: `Preparada…` en bitácora tras `fijarPendiente`; marca vieja borrada antes de mover. Correcto. `usada=true` + borrar el
  temporal ante cualquier fallo después de `tomar` evita el reintento sobre una copia ya ajustada.
- Fases de instalación: recorrí cada corte posible.
  * Corte dentro de `apartar`: `completarApartado` (corre antes) o deja la base intacta (rama `Files.exists(base)` repite todo) o
    termina de apartar (base ausente, `fase=apartando` → `masReciente`, que es la carpeta recién apartada).
  * Corte tras `apartar` y antes de `instalando`: igual, `masReciente`.
  * Corte tras `instalando` y antes de mover: base ausente, `carpetaDe(anterior)` validada (solo nombre simple con el prefijo).
  * Corte tras mover y antes de quitar la marca: `pendiente` ausente → rama final repite `alInstalar` (idempotente: mover
    `traslado-en-curso` con REPLACE y `marcarInstalada` si no existe) y anota. Correcto.
- `sePuedeReemplazar`: bloqueada/sin acceso/versión más nueva/ocupada dejan la copia pendiente y `decidir()` muestra el aviso de
  siempre; en esos casos la app no abre la base, así que no se entregan folios entre la confirmación y la instalación.
- Folios reservados: `reservarFolios` (temporal sincronizado + movimiento atómico, antes de la marca) y `folioReservado` (ante un
  archivo ilegible no adivina). `folioMinimo` sin vigente usa `max(ultimoCopia, reservado-1)`: 1.ª recuperación 1000001, 2.ª
  2000001. Con vigente la fórmula no cambia. Una reserva que quedó porque `fijarPendiente` falló solo salta una serie (inocuo).
- Bloqueo del jefe de la copia: el conteo está sincronizado, BCrypt fuera del candado, `MAX_INTENTOS`/`BLOQUEO` iguales a los del
  login, clave por tienda+nombre; el acierto limpia el conteo y un bloqueo vencido reinicia en 1. Correcto.

## Hallazgos nuevos (todos bajos, no bloquean)
1. (baja) `Restauracion.java:205` y `:207`: en la fase `fallida` la copia apartada sale de `fase.get("copia")` sin validar (a
   diferencia de `carpetaDe`). Con una marca alterada o vacía, `carpeta.resolve("")` es la carpeta de datos y `Files.move` lanza
   `IOException` en cada arranque. Corrección: validar nombre simple con prefijo `restauracion-fallida-` y, si no es válido,
   usar un nombre nuevo.
2. (baja) `RestauracionService.java:~246-252` (`descartar`) vs. `tomar`: `descartar` comprueba `confirmando` y después pone
   `usada`; `tomar` hace CAS y después lee `usada`. Con hilos concurrentes ambos podrían pasar y la confirmación quedaría sin
   temporal (falla con mensaje de error, sin daño). La pantalla lo impide con `trabajando`; basta un comentario o poner ambos
   pasos bajo un mismo `synchronized (p)`.
3. (baja) `RestauracionService.java:~340-370` (`INTENTOS`): el mapa estático crece sin límite y se pierde al cerrar OKZO (el
   archivo es del atacante de todos modos). Aceptable; documentado como decisión.
4. (baja, pruebas) Sin prueba propia: corte en `fase=apartando` con la base ausente (`masReciente`), `apartarSueltos` y
   `folioMinimo` con el mínimo de la copia mayor que su último folio. Las tres rutas las verifiqué leyendo y son correctas.

Veredicto: APROBADO
