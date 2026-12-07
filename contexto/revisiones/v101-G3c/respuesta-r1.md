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

## Respuesta a Astra y Sol (r1)
- **[MEDIA] Alcohol fuera de la vista y Enter que aprobaba sin verlo:** corregido.
  - La marca va junto al precio y la unidad, antes del costo, el mínimo y la mercancía. En la captura 19e se ve sin
    desplazar, a 1280×800.
  - Al aprobar, Enter en un campo lleva a la marca, y Enter ahí aprueba. Lo dice el texto bajo la casilla.
- **[Sol MEDIA] El costo al aprobar:** corregido.
  - Se registra exactamente el costo que el jefe confirma; si lo deja vacío, la entrada va sin costo.
  - El formulario le muestra el costo del alta, en su unidad, cuando el producto no tenía costo.
  - Prueba: `CajeroDaDeAltaProductosTest.sinCostoAlAprobarLaEntradaVaSinCosto`.
- **[MEDIA] «Revisar productos» conservaba la categoría:** corregido. Desde Inicio se eligen «Todas las categorías» y
  «Mostrar: Por aprobar» dentro del mismo bloque `llenando`.
- **[MEDIA/BAJA] Pendiente desactivado:** corregido.
  - Ya no ofrece «Revisar y aprobar»; dice «reactívalo para revisarlo y aprobarlo».
  - Al reactivarlo, dice «Se reactivó «X». Sigue por aprobar…».
- **[Astra MEDIA] Lo bloqueado casi no se leía:** corregido. Una línea con el contraste normal dice «Lo cambia el
  jefe: $26.00 por pieza · bebida alcohólica» (captura 19c).
- **[Sol MEDIA] Un fallo de la base no se mostraba:** corregido. `ProductoDialogo` atrapa `DatosException` («No se pudo
  guardar. Intenta de nuevo…») y conserva lo capturado. El resultado se acepta fuera de ese manejo, así que un fallo al
  recargar la lista no se confunde con un fallo al guardar.
- **[Astra BAJA] «Los dio de alta un cajero»:** corregido. Ahora dice «Caja no los vende hasta que los apruebes. Antes
  de aprobar, revisa el precio, la unidad y si se trata de una bebida alcohólica.».
- **[Sol] Tabla de G3:** al día. Incluye el proveedor habitual y la marca de alcohol, también en la descripción del
  permiso.
