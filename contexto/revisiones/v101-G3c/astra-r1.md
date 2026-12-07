VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ProductoDialogo.java:238` — En `19e-jefe-revisa-y-aprueba.png`, el jefe ve «Aprobar Enter», pero la casilla «Es bebida alcohólica» queda fuera de la vista inicial, incluso a 1280 × 800. Además, Enter desde el campo de precio ejecuta la aprobación (`ProductoDialogo.java:183`).
   Por qué importa: el encabezado pide comprobar tres datos. El jefe puede revisar precio y unidad y aprobar sin haber visto cómo quedó clasificado el producto.
   Sugerencia: agrupar la casilla con la unidad y el precio al principio de la revisión. Dejar costo, mínimo y mercancía recibida después de esos tres datos.

2. [MEDIA] `ProductosSeccion.java:237` — «Revisar productos» desde Inicio conserva la última categoría elegida. El panel reutiliza la vista de Productos y, al mostrarla, restaura esa categoría (`PanelAdministradorController.java:127`, `ProductosSeccion.java:147`).
   Por qué importa: si el jefe dejó seleccionada «Botanas» y el alta pendiente está «Sin categoría», Inicio anuncia un pendiente, pero su botón abre una lista sin coincidencias.
   Sugerencia: al entrar desde el aviso, seleccionar «Todas las categorías» y mostrar todos los pendientes activos que cuenta Inicio.

3. [MEDIA] `ProductosSeccion.java:251` y `ProductosSeccion.java:296` — Un pendiente desactivado ofrece «Revisar y aprobar», aunque el servicio exige reactivarlo primero. Al reactivarlo, la pantalla afirma que «ya se puede vender», aunque sigue por aprobar (`ProductoService.java:177`, `Producto.java:35`).
   Por qué importa: en dos pasos consecutivos, la interfaz anuncia una acción que todavía no está disponible. El jefe puede dar por terminada la revisión mientras Caja sigue sin vender el producto.
   Sugerencia: para un pendiente desactivado, indicar «Reactiva el producto para revisarlo». Tras reactivarlo, confirmar «Se reactivó. Sigue por aprobar» y habilitar «Revisar y aprobar».

4. [MEDIA] `19c-cajero-edita.png` — El precio `26.00`, la unidad seleccionada y la marca de alcohol se ven tan atenuados que cuesta leer sus valores. «Lo que está en gris lo cambia el jefe» explica el permiso, pero obliga al cajero a distinguir los campos por el tono.
   Por qué importa: al editar el nombre o el código de una cerveza, el cajero necesita poder comprobar su precio, su unidad y su clasificación.
   Sugerencia: presentar los valores bloqueados como texto de consulta con el contraste del tema. Por ejemplo, «$26.00 por pieza» y «Bebida alcohólica», con una indicación de quién puede cambiarlos.

5. [BAJA] `19d-inicio-por-aprobar.png` — Debajo de «1 producto por aprobar» aparece «Los dio de alta un cajero». El detalle también atribuye todas las altas a una sola persona cuando hay varias.
   Por qué importa: el texto pierde concordancia justo donde el jefe comprueba cuántos productos requieren atención.
   Sugerencia: usar una instrucción válida para cualquier cantidad, como «Antes de aprobar, revisa el precio, la unidad y si se trata de una bebida alcohólica».

## Choques con el resto del proyecto

En `19b-cajero-alta-por-aprobar.png` y `19f-jefe-aprobo.png` se ve el selector «Mostrar». Los commits solicitados usan casillas independientes (`ProductosSeccion.java:44–46` y `:89`, en `0446c87`). Las capturas permiten revisar los mensajes y estados visibles, pero corresponden a otra versión de los filtros. Las seis muestran el tema claro a 1280 × 800. El aspecto en oscuro, a 1000 × 640 y con otras letras y densidades queda sin verificación visual en esta ronda.

## Lo que está bien

`19a` explica cuándo entran al inventario las 24 piezas recibidas. `19b` muestra existencia cero y la marca textual «Por aprobar», sin exponer el costo. `19f` confirma por nombre qué producto se aprobó y explica por qué la lista quedó vacía.