# Respuesta a Sonnet r1 · G3c (notas aplicadas tras la aprobación)

Commit «G3c: notas de Sonnet r1».

- **[BAJA] Marcar alcohol no exigía un permiso concreto:** corregido.
  - Marcarlo exige «Alta y edición de productos», porque clasificar el producto es dato del producto.
  - En el formulario, la casilla queda en gris sin ese permiso.
  - Prueba: `sinPermisoDeDatosNoMarcaAlcohol`.
- **[BAJA] Se podía aprobar un producto desactivado:** corregido. `aprobar` responde «está desactivado: reactívalo
  antes de aprobarlo» y no registra nada. Lo cubre `elJefeVeLosProductosPorAprobarEnLaListaYNoCuentaLosDesactivados`.
- **[BAJA] Faltaban pruebas de importación, cobro y reanudación:**
  - importación: agregada (`laImportacionNoTocaLoQueEstaPorAprobar`);
  - cobro y reanudación: no se pueden alcanzar desde la pantalla. Un producto solo está por aprobar desde su alta, y
    `agregar` ya lo rechaza (probado), así que nunca llega a un ticket. Las revisiones de `cobrar` y de la reanudación
    quedan como defensa.
- **[INFO] La búsqueda de Caja filtraba después del límite de 30:** corregido. El DAO excluye en SQL lo que está por
  aprobar.
- **[INFO] La fecha de la entrada es la de la aprobación:** se deja así. La mercancía entra al inventario cuando el
  jefe lo aprueba, y el alta original queda en la bitácora (`ALTA_PRODUCTO`).
- **[INFO] Un producto rechazado conserva su código:** se deja así, como cualquier producto desactivado. El aviso de
  código repetido ya dice «reactívalo en lugar de darlo de alta otra vez».
