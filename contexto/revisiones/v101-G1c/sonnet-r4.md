# Revisión de código · 1.0.1 · G1c · ronda 4 (Claude Sonnet, verificación)

Revisé `Restauracion.instalarSiHay`, `reemplazarTomada`, `guardarAparte`, `reemplazar`, `apartarSueltos`, `borrarTemporales`, los
nombres por base, `RestauracionService` (temporal) y el aviso de `ConfiguracionInicialController`/FXML. Solo lectura.

## Resueltos
- **Mis hallazgos r3.** (1) `-journal`: `DIARIOS = -wal, -shm, -journal` se usa en `guardarAparte` (base dañada, copia tal cual) y
  en `apartarSueltos` (se renombran antes de reemplazar); en la rama «no hay base» también pasa por `reemplazar`. Reanudable: si
  se corta tras renombrar, la copia ya tiene los diarios y la base dañada sigue en su sitio. (2) `reemplazarTomada` lleva
  `reemplazada` y `cerrarSinDetener`: un error al cerrar ya no cambia el resultado. (3) `OCUPADA` ante `SQLException` se acepta
  (seguro, no toca nada). (4) pruebas agregadas.
- **Sol r3-1 (canal abierto).** El `FileChannel` de lectura se abre después de `BEGIN EXCLUSIVE`, se copia con `transferTo` y se
  cierra en el `finally` después de `reemplazar` (Linux). Ninguna otra operación dentro del bloque cierra un descriptor de la base
  (`publicarMarca`, `apartarSueltos`, `sincronizarCarpeta` tocan otros archivos/inodos; los bloqueos POSIX son por inodo). Orden
  de cierre correcto: conexión y luego canal, ambos sobre el inodo viejo. En Windows se copia con la base tomada (SQLite solo
  bloquea rangos de bytes lejanos) y se reemplaza al soltar, con el candado de instancia.
- **Sol r3-2 (una inspección).** Un solo `inspeccionar(base)` y un `switch` completo: BLOQUEADA/SIN_ACCESO/versión nueva/no se
  pudo tomar → aplazan sin tocar; solo ILEGIBLE llega a la rama sin conexión; NO_EXISTE reemplaza. Ya no hay segunda lectura que
  pueda cambiar de estado.
- **Sol r3-4 (nombres por base).** Pendiente, marca, temporal de marca, temporales de preparación y copia fallida derivan del
  nombre de la base (`raiz`); los prefijos no se solapan entre bases distintas de una misma carpeta (`.okzo-restauracion-*` vs
  `.otra-restauracion-*`). `nombreSimple` valida con el prefijo por base.
- **Sol r3-5 (aviso).** La etiqueta `avisoRestauracion` se llena una sola vez con `tomarRestauracionInstalada()`; el estado
  aplazado se guarda aparte, así que no se consume por error.

## Riesgos nuevos
Ninguno que bloquee. Observación baja (no requiere cambio): `reemplazarTomada` devuelve vacío si `BEGIN EXCLUSIVE` falla después
de que `abrirExclusiva` ya dejó la base en diario DELETE; es inocuo (OKZO la vuelve a poner en WAL al abrir).

Veredicto: APROBADO
