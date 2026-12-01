# Respuesta de Opus · seccionC · ronda 3 (Astra CAMBIOS, Sol CAMBIOS, Sonnet APROBADO con 2 BAJA)

Pruebas: **138** (dos corridas seguidas, todas pasan). Ampliadas: `unConteoSobreUnaExistenciaQueCambioNoSeGuardaHastaRevisarlo`
(una venta que llega DESPUÉS del aviso se vuelve a detectar); `VistasTest` paso 3c (captura `9c3`): otra ventana crea y
asigna una categoría y cambia la unidad mientras el jefe cambia el precio.

Desde aquí, por el flujo (`06-flujo-revision.md`), las rondas son de **verificación**.

| Hallazgo | Corrección |
|----------|------------|
| Sol 1 (el ajuste adoptaba una lectura posterior a la comparada) | `InventarioDesactualizadoException` trae `producto()` y `referencia()` **tal como se compararon dentro de la transacción**. Los diálogos de ajuste y entrada se ponen al día con ellos (ya no releen). Si otro movimiento llega antes de reintentar, la referencia del aviso no lo incluye y se vuelve a detectar (probado). |
| Sol 2 (conflicto con cambio de unidad: precio por pieza quedaba como precio por kilo) | Los rótulos dicen la unidad: "Precio de venta por kilo", "Costo por kilo", "Stock mínimo en kilos". Si otra ventana cambió la unidad y el formulario la adopta, el precio, el costo y el mínimo **que el jefe capturó** se marcan para revisar ("Revisa el precio (ahora es por kilo)"); los que no tocó toman los valores nuevos. Prueba de pantalla 3c. |
| Sol 3 / Astra 1 / Sonnet 1 (categoría o proveedor nuevos no estaban en el selector) | Antes de ponerse al día, el formulario **recarga las opciones** de categoría y proveedor (conservando lo elegido); si la opción vigente sigue sin estar (desactivada), se agrega como "(desactivado, se conserva)". Prueba 3c: el selector muestra "Semillas y granos", recién creada. |
| Sonnet 2 (comparación de texto exacta) | La comparación es **por valor**: montos con `Dinero.aCentavos` ("29.5" = "29.50"), cantidades con la unidad, textos sin espacios repetidos. |
| Sol 4 (falla del historial tras guardar) | `recargarHistorial` devuelve si se cargó y **vacía primero** la tabla y el cursor (nunca quedan movimientos de otra consulta bajo otro título). La confirmación tras guardar considera lista **e** historial: si alguno falla, dice que el movimiento sí se guardó. |
| Astra 2 (el encabezado tapaba el renglón elegido) | El desplazamiento al renglón se hace en el siguiente turno de JavaFX, ya con la tabla acomodada (Productos e Inventario). |
| Encontrado al probar | El mensaje de error del diálogo se recortaba con "…" cuando el diálogo llegaba a su alto máximo: ahora nunca baja de su alto necesario (cede el cuerpo desplazable). Captura `9c3`. |
