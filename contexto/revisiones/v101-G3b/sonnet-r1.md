# Sonnet · G3b · ronda 1 (código, commit f0e9901)

Revisé de solo lectura todo el diff: servicios, V11, navegación, pantallas y pruebas.

## Rutas de costos (servicios, excepciones, diálogos, mensajes)
Cerradas las que entran en el alcance:
- `ProductoService.listar` y `buscar`, `InventarioService.stockBajo` e `historial` aplican `veCostos` dentro de la misma
  lectura, y devuelven `sinCosto` (costo 0) o el movimiento con `costoUnitario` nulo.
- `InventarioDesactualizadoException` ya no lleva el costo: `desactualizado(p, veCostos, ...)` la construye con
  `sinCosto(p)`. Los mensajes de ajuste y entrada no citan costos. El único mensaje con costos (`CAMBIO_COSTO` en la
  bitácora) solo se arma si `veCostos`.
- `ProductoDesactualizadoException` sí lleva el producto completo, pero solo la lanzan `editar` y `cambiarActivo`, que
  siguen siendo del jefe.
- `entrada` y `ajustar` devuelven `CambioExistencia` (existencias y unidad), sin producto.
- `EntradaDialogo` sin costos: oculta el último costo, y «Usar…» ya no lo copia.
- Las columnas «Costo» y «Costo u.» no se arman para el cajero.

## Rutas hacia operaciones del jefe y saltos de `exigir`
- Siguen en `exigirJefe`: `ProductoService.proveedores`, `unidadFija`, `crear`, `editar`, `cambiarActivo`; en categorías,
  todo salvo `listar`; en `DirectorioService`, `cambiar` y `cambiarActivo`; los clientes (permiso `null`); `TiendaService`
  y Usuarios.
- Cada entrada de cajero revisa en el servicio, dentro de la transacción: `exigir` y `veCostos` leen la misma
  transacción (BEGIN IMMEDIATE o foto de lectura), así que no hay carrera entre quitar un permiso y usarlo.
- La interfaz solo oculta (`mostrarSi`, atajos con guardas). Las rutas que quedan activas (Enter y doble clic en
  Productos y Proveedores) solo se registran para el jefe.
- `PanelAdministradorController.irA` rechaza en silencio una sección no permitida, así que ningún aviso ni atajo lleva a
  Configuración, Usuarios o Inicio desde el panel del cajero.

## Navegación
- `irAlPanel` vuelve a armar el panel del cajero cada vez. `cargar` no toca `antesDeSalir`, así que la acción de la
  caja (pausar la venta) sigue registrada mientras el cajero está en el panel: cerrar sesión o la X pausan el ticket.
  `entrarAlPanel` pone a null `cajaGuardada` y `panelGuardado` y sus asignaciones posteriores dan la secuencia correcta
  en ambos sentidos. La caja conserva su raíz y su ticket.
- `irADondeEstaElAviso` ahora también devuelve a la caja al cajero si la pausa falla.
- `PanelAdministradorController` sin secciones: con `permitidas` vacío muestra el mensaje y no deja `actual` nulo en
  `AL_VOLVER`. Con TARJETAS forzó el menú lateral para el cajero.
- F5: `atajo` ya ignora el teclado si hay un diálogo abierto. `irAlPanel` consulta los permisos en vivo, así que sirve
  aunque el botón no se haya pintado, y avisa con un mensaje claro si ya no hay panel.

## V11
- Ninguna línea de comentario contiene `;` (comprobado con grep). `ALTER TABLE ... ADD COLUMN ... NOT NULL DEFAULT 0 CHECK`
  es válido en SQLite. El `UPDATE` condicional deja la bandera en 1 solo si ya hay cajeros; una tienda nueva queda en 0.
  `MigracionesTest` lo cubre.

## Pruebas
Cubren costos nulos en listado, búsqueda e historial, entrada sin cambio de costo del catálogo, ajuste delegado con
bitácora, aviso sin costo en el desactualizado, proveedores (solo activos, no edita ni desactiva, clientes son del jefe)
y el aviso de permisos.

## Hallazgos
1. [BAJA] `BarraSuperiorController` (línea ~34): `Seccion.hayPanelParaLaSesion()` lee la base de datos al armar la barra
   del cajero, sin `try/catch`. Antes no había lectura aquí. Si la base falla justo en ese momento, Caja no carga.
   Arreglo: capturar `RuntimeException`, dejar oculto el botón y registrar el detalle; F5 ya da su propio mensaje.
2. [BAJA] `BarraSuperiorController`: la barra se arma una sola vez por caja. Si el jefe concede permisos a media jornada,
   el botón «Productos  F5» no aparece hasta el siguiente inicio de sesión (F5 sí funciona, pero no se descubre). Si se
   revocan, el botón sigue y el panel muestra el mensaje «El jefe ya no te permite…» (sin fallo). Aceptable. Si se
   quiere, `alVolver` de la caja puede volver a evaluarlo.
3. [BAJA] `CatalogoService.buscar` y `porCodigo` (Caja: escaneo y F2) devuelven el `Producto` completo con
   `costoCentavos` a cualquier cajero, como antes de G3. No se muestra, pero la regla 4 («no recibe costos») no se cumple
   en esa ruta. Arreglo opcional: devolver `sinCosto` en ese servicio, o aclarar en `04-ux-seguridad.md` que la regla
   habla de lo que se muestra.
4. [BAJA] `V11__permisos_usuario.sql`: se amplió una migración que el commit anterior (G3a) ya contenía. Si alguna base
   (de desarrollo o de un probador) ya migró con la G3a, no tendrá la columna `revisar_permisos`; el aviso de Inicio se
   traga el error y `permisosRevisados` fallaría. No pasa si la 1.0.1 no se ha entregado a nadie; si se entregó, hay que
   mover el cambio a V12.
5. [INFO] `CategoriaService.listar`: quedaron dos Javadoc seguidos (el primero huérfano). Además, el cajero puede pedir
   categorías inactivas, y en Productos «Ver desactivados» también le muestra productos desactivados. Es de solo lectura.
   Decidir si es lo deseado (en Proveedores sí se limitó a los activos).
6. [INFO] `InventarioService.entrada`: el costo que escribe el cajero queda en el movimiento (no en el catálogo) y el
   jefe lo verá como «Costo u.» en el historial. Es lo documentado; solo conviene que el jefe lo sepa (la ayuda del
   diálogo ya lo dice). El Javadoc del método sigue diciendo «pasa a ser el costo del producto»: actualizarlo.
7. [INFO] `VistaSeccion` captura `deLaSesion()` al construirse (una lectura por sección, también para el jefe). Es barato y
   correcto; el servicio vuelve a exigir.

Sobre las preguntas del alcance: no encontré una ruta por la que el cajero reciba costos desde un servicio de
Productos, Inventario o Proveedores, ni una que llegue a una operación del jefe o se salte `exigir`. La navegación Caja y
Productos conserva el ticket y la pausa al salir.

Veredicto: APROBADO
