# Revisión de código · 1.0.1 · G1c · ronda 5 (Claude Sonnet, verificación)

Revisé `Restauracion` (carpeta privada por base, `fijarPendiente`, `instalarSiHay`, `reemplazar`, `terminarFallida`,
`borrarTemporales`, `publicarMarca`) y `RestauracionService.preparar/borrar`. Solo lectura.

## Sol r4 resuelto
- **`caja` vs `caja.db`.** La carpeta es `.<nombre completo de la base>.restauracion/` (`.caja.restauracion` y
  `.caja.db.restauracion`): ya no se quita `.db`, así que no hay colisión. Además `fijarPendiente` escribe `destino=<base>` en la
  marca y `instalarSiHay` lo compara: si no coincide, `huella = null` y la copia se aparta como fallida sin instalar. El prefijo de
  la copia fallida (`<base>.restauracion-fallida-`) también es por nombre completo y `nombreSimple` lo valida.
- **Limpieza de vecinos.** `borrarTemporales` solo itera `preparando-*` dentro de la carpeta privada, más `marca.tmp`; el
  `pendiente.db` sin marca también está dentro. Nada fuera de esa carpeta se borra. Si la carpeta no existe, `instalarSiHay`
  regresa sin hacer nada.

## Riesgos nuevos revisados (ninguno)
- Mover entre carpeta privada y carpeta de la base: son hermanas en el mismo sistema de archivos, así que `ATOMIC_MOVE` vale
  (pendiente → base, pendiente → copia fallida). `reemplazar` sincroniza la carpeta de la base y la privada; `terminarFallida`
  y el final de `instalarSiHay` sincronizan ambas; `publicarMarca` sincroniza la privada donde está la marca. En Windows
  `sincronizarCarpeta` no hace nada, como antes. Esas sincronizaciones abren otros inodos, no el de la base, así que no afectan
  los bloqueos POSIX de la conexión exclusiva.
- Reanudación por fases: sin cambios de lógica; la marca vive en la carpeta privada y conserva `destino`, `huella`, `fase`,
  `anterior`. Corte tras reemplazar: sin `pendiente`, `destino` coincide y `huella(base)` coincide → instalada. Corte durante
  `fallida`: se reanuda con el nombre validado.
- `preparar`: `nuevoTemporal` crea la carpeta privada (permisos privados) y devuelve `preparando-<uuid>.tmp`; los fallos hacen
  `borrar(temporal)` con sus diarios dentro de esa carpeta; `descartar` igual. La carpeta queda vacía y oculta, inofensiva.
- `folios-reservados` sigue compartido por carpeta y por identificador, tomando el máximo: solo puede saltar una serie de más, nunca
  repetir. Sin cambio de riesgo.

Veredicto: APROBADO
