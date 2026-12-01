# Respuesta de Opus · seccionC · ronda 1 (Astra CAMBIOS, Sol CAMBIOS, Sonnet APROBADO con 6 BAJA)

Pruebas: **136**, todas pasan (dos corridas seguidas). `JefeCatalogoTest` creció a 24 casos; nuevo
`MigracionesTest.unaBaseEnV3ConMovimientosPasaAV4SinPerderNada`.

| Hallazgo | Corrección |
|----------|------------|
| Sol 1 / Sonnet 2 (cambio de unidad con el producto en un ticket) | La unidad también queda fija si el producto está en una venta **pausada o reanudada** (`ProductoDAO.enVentasAbiertas`). Para el ticket en memoria, **Caja comprueba la unidad vigente** al agregar (contra la del producto escaneado), al subir una cantidad y **al cobrar**, dentro de su transacción: si cambió, "quítalo del ticket y vuelve a agregarlo". `Ticket.agregar` solo combina renglones de la misma unidad. Pruebas: `laUnidadTampocoCambiaSiElProductoEstaEnUnaVentaEnPausa`, `cajaNoCobraNiAgregaUnRenglonCuyaUnidadCambio`. |
| Sol 2 (edición concurrente pisa cambios) | `ProductoService.editar(id, original, datos)`: compara los datos con los que se abrió el formulario contra lo guardado, dentro de la transacción. Si difieren, `ProductoDesactualizadoException` dice qué cambió (p. ej. "ya no es bebida alcohólica"); el formulario conserva la captura y el siguiente Guardar compara contra la versión avisada. Prueba: `siOtraVentanaCambioElProductoNoSePisaSuCambio`. |
| Sol 3 (unidad y existencia de referencia en entradas/ajustes) / Sonnet 5 | `entrada(...)` y `ajustar(...)` reciben la **unidad capturada**; el conteo recibe además la **existencia vista**. Si cambiaron, `InventarioDesactualizadoException`: el diálogo se refresca con el producto al día, conserva lo capturado y explica; guardar otra vez confirma. Prueba: `unConteoSobreUnaExistenciaQueCambioNoSeGuardaHastaRevisarlo` (Caja vende 2 mientras el jefe cuenta). |
| Sol 4 (entrada precargada con costo y proveedor del catálogo) | Costo y proveedor **empiezan vacíos**; el catálogo se muestra como referencia ("último costo $24.00 · proveedor X") con el botón **"Usar último costo y proveedor"**. |
| Astra 1 / Sol 5 (existencias negativas fuera de las alertas) | **Por resurtir = negativa o en su mínimo** (`Producto.requiereResurtir`, misma regla en el SQL de `stockBajo` y del filtro). Lo negativo va primero en Inicio ("-1 (negativo)") y se marca "Negativo"; el filtro se llama "Solo por resurtir". Prueba: `lasExistenciasNegativasSiempreSonAlerta`. |
| Sol 6 (historial limitado a 200) | Páginas de 200 con cursor (fecha, id) y botón **"Cargar anteriores"**; debajo se dice el alcance ("Mostrando los 200 más recientes" / "Son todos: N movimientos"). Prueba: `elHistorialVaDelMasRecienteAlMasAntiguoYSeCargaPorPaginas` (incluye dos movimientos en el mismo segundo). |
| Sol 7 (el aviso se borraba al recargar) | `VistaSeccion.confirmar(listaAlDia, texto)`: el aviso se muestra **después** de recargar; si la lista no se pudo actualizar, dice que el cambio sí se guardó. |
| Astra 2 (renglón fuera de vista tras un ajuste) | Al recuperar la selección, `scrollTo`. Captura `9e`: «Papas sal 45 g» elegida y visible con 38. |
| Sol 8 (foco a la búsqueda tras un diálogo) | `enfoqueTrasDialogo()`: Productos, Inventario y Categorías regresan a la lista si hay algo elegido. |
| Astra 3 (táctil sin agrandar selector y casillas) | `.densidad-tactil .combo-box-base` y `.check-box` (con su casilla) crecen en em. Además, las tablas del jefe tienen alto mínimo de 11em y la sección se desplaza si no cabe (la tabla ya no se aplasta a un renglón). |
| Astra 4 (borde del menú cortado) | El ancho va en el desplazable (13.5em) y no en el contenido; borde solo del lado derecho (pestañas: abajo). |
| Astra 5 (mensaje de lista vacía con todo desactivado) | "No hay productos activos. Da de alta uno… o marca «Ver desactivados»" (igual en categorías). |
| Sonnet 1 (merma mayor que la existencia) | El diálogo marca en rojo "Quedará en -90 (en negativo)" y pide un **segundo Enter**; el servicio lo permite (es pérdida real). Prueba: `unaMermaMayorQueLaExistenciaLaDejaEnNegativo`. |
| Sonnet 3 (costo 0 y auditoría del costo) | **0 = no se sabe** también en entradas (no toca el costo del producto). El cambio de costo, por edición o por entrada, queda en la bitácora (`CAMBIO_COSTO`). |
| Sonnet 4 (búsqueda sin acentos) | Búsqueda del jefe **y de Caja (F2)** sin mayúsculas ni acentos (`core/util/Textos`, filtro en Java). Prueba: `laBusquedaIgnoraMayusculasYAcentosYEsLiteral`. |
| Sonnet 6 (pruebas faltantes) | V3→V4 con datos, permisos del cajero en inventario y categorías, merma negativa, unidad con ticket: agregadas. |
