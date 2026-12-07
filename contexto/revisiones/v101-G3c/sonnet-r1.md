# Sonnet · G3c · ronda 1 (código, commit de G3c)

Revisé de solo lectura el diff completo: V12, DAO, `ProductoService`, `Permisos`, Caja, Inventario, Importación,
`ProductoDialogo`, `ProductosSeccion`, `InicioSeccion`, `PanelJefe.irA(seccion, preparar)` y las pruebas.

## Corrección a mi ronda G3b
En `v101-G3b/sonnet-r1.md`, hallazgo 3, dije que `CatalogoService` entregaba el costo al cajero. Era un error mío
(busqué «costo» en minúscula y no vi `Permisos::sinCosto`): el catálogo de Caja ya quitaba el costo. Retiro ese hallazgo.
G3c conserva el `.map(Permisos::sinCosto)` en `porCodigo` y en `buscar`.

## Campos sin permiso, alcohol y costos
- `editar` abre con `exigirAlguno(ALTA, PRECIOS)`. `guardarCambios` compara la versión **antes** de mirar permisos y con
  los datos que el usuario puede ver (`veCostos ? actual : sinCosto(actual)`). Un cajero sin costos nunca recibe un
  costo: la excepción de desactualizado lleva `vigente` ya sin costo, y el mensaje solo cita «costo X → 0» con el X que
  él mismo mandó. `editar` y `crear` devuelven `paraVer`.
- `exigirPermisosDeCampos` cubre cada campo: datos con «Alta y edición», precio y unidad con «Cambiar precios y
  costos» (salvo un producto por aprobar con «Alta y edición»), costo con precios. Sin `veCostos`, `conCosto` fuerza el
  costo guardado, así que no se puede cambiar por esa vía. Quitar la marca de alcohol lo rechaza para todo cajero. La
  comprobación corre dentro de la transacción, sobre `actual` leído en ella.
- `crear` por un cajero: pide «Alta y edición»; un costo distinto de cero pide precios; una existencia inicial pide
  «Registrar entradas». El producto nace aprobado y se marca por aprobar con `guardarAltaPendiente` en la misma
  transacción (todo o nada). La bitácora no lleva costos.
- `aprobar`, `altaPendiente` y `porAprobar` son del jefe. Dos aprobaciones seguidas: la segunda no encuentra la alta y
  avisa, porque la transacción es BEGIN IMMEDIATE.

## Venta, movimiento e importación de un producto por aprobar
- Caja: `CatalogoService.porCodigo` (aviso claro) y `buscar` (lo filtra); `VentaService.productoALaVenta` (agregar y
  cambiar cantidad), `cobrar` y `revisarCatalogo` (reanudar) usan `aLaVenta()`. No hay forma de que quede en un ticket:
  la marca solo se pone al crear.
- Inventario: `exigirAprobado` rechaza entrada y ajuste dentro de la transacción. Importación: rechaza el existente por
  aprobar, y los nuevos solo los crea el jefe.
- Al aprobar, `moverExistencia` usa `Long.valueOf` (sin desempaquetar el null del costo), el usuario del movimiento es
  quien recibió la mercancía, y la cantidad y la unidad son las que confirma el jefe (`validarCantidad` con la unidad
  final). Todo (datos, entrada, quitar la marca y bitácora) queda en una transacción.

## V12 y DAO
- Ningún comentario de V12 contiene `;` (grep). `ADD COLUMN ... NOT NULL DEFAULT 0 CHECK` es válido. `COLUMNAS` incluye
  `por_aprobar` y todas las consultas de productos que pasan por `mapear` usan `COLUMNAS`. El `INSERT` tiene 13 columnas y
  13 marcadores. `altaPendiente` exige la marca, así que una fila huérfana no se lee. `contarPorAprobar` cuenta solo los
  activos, como dice el alcance.

## Pantallas
- `ProductoDialogo`: `inicial` está en `numericos` y `unidadDe[inicial]` es la unidad pendiente. Si el jefe cambia la
  unidad, el mecanismo ya existente de «valor pensado en otra unidad» pide confirmar la cantidad en la nueva (se coloca
  el texto antes de instalar los listeners, así que no se desincroniza). Sin costos, el campo y la ganancia no se arman y
  el servicio conserva el costo. El estado gris de los campos coincide con las reglas del servicio.
- `ProductosSeccion`: botones y atajos según permisos; «Revisar y aprobar» solo para el jefe. `irA(seccion, preparar)`
  respeta el filtro de secciones permitidas (no prepara una sección que no se abre) y prepara antes de mostrar.
- `InicioSeccion`: el aviso falla en silencio si no se pudo leer, y es solo del jefe.

## Hallazgos
1. [BAJA] `ProductoService.guardarCambios` / `exigirPermisosDeCampos` y `ProductoDialogo`: marcar un producto como alcohol
   no exige ningún permiso concreto. Un cajero con solo «Cambiar precios y costos» (sin «Alta y edición») puede marcar
   alcohol, y la casilla le aparece activa. Solo el jefe puede quitarla, y mientras tanto Caja limitaría la venta por
   horario. Sugerencia: exigir «Alta y edición» para cambiar la marca (en servicio y casilla), o documentarlo.
2. [BAJA] `ProductoService.aprobar`: no comprueba `actual.activo()`. Un producto que el jefe rechazó (desactivado, sigue
   por aprobar) se puede abrir y aprobar; registra una ENTRADA a un producto desactivado, algo que `entrada` normal
   prohíbe. Sugerencia: exigir que esté activo (o reactivarlo en el mismo acto) y mostrar el aviso.
3. [BAJA] Pruebas: no hay caso para la importación de un producto por aprobar, para `cobrar` o reanudar con uno por
   aprobar, ni para la edición del precio o la unidad de una propuesta por otro cajero con la cantidad pendiente ya
   capturada en otra unidad. El código lo cubre, pero conviene fijarlo.
4. [INFO] El movimiento de entrada al aprobar lleva la fecha de la aprobación y al cajero como autor (decisión del
   alcance); la fecha en que llegó la mercancía queda solo en la alta pendiente, que se borra. Considerar guardar «alta del
   {fecha}» en la referencia.
5. [INFO] Un producto rechazado conserva su código (la validación cuenta también los desactivados): para reutilizarlo, el
   jefe debe editar el rechazado. Está bien, pero conviene decirlo en el aviso de rechazo.
6. [INFO] `CatalogoService.buscar` aplica el filtro de por aprobar después del límite de 30 en el DAO: con muchas
   coincidencias por aprobar podría devolver menos resultados. Improbable.

Sobre las preguntas: no encontré ruta por la que un cajero cambie un campo sin su permiso, quite la marca de alcohol, reciba
un costo o venda, mueva o importe un producto por aprobar. El formulario explica con un aviso qué revisa el jefe y deja
en gris lo que no le toca.

Veredicto: APROBADO
