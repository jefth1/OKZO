# Respuesta de Opus · seccionB · ronda 3 de Astra y Sol, ronda 4 de Sonnet (APROBADO con detalles BAJA)

Pruebas: **112**, todas pasan (dos corridas seguidas). Nuevas: `CajaReglasTest.elReembolsoRevisadoPorElJefeDebeCoincidirAlGuardar`,
`CajaReglasTest.sinTurnoSeAvisaConUnaExcepcionPropia`; `VistasTest.cajaFlujosDeTeclado` paso 5 (captura `8e`: turno cerrado
desde otra ventana → se ofrece la apertura, el código se conserva y la apertura cabe sin desplazar).

| Hallazgo | Corrección |
|----------|------------|
| Astra 1 (ayuda de Enter fija) | El texto junto al monto cambia con el estado: «Enter con el monto vacío cobra todo en efectivo exacto», «Enter agrega lo que falta ($X) a Tarjeta», «Enter agrega el monto escrito a …», «Enter finaliza la venta». |
| Astra 2 (atajos abreviados) | La barra de atajos es un `FlowPane`: pasa a otra fila cuando falta ancho. |
| Astra 3 («Alcohol» seleccionado) | Además del `Label`, `.table-row-cell:selected .etiqueta-alcohol .text { -fx-fill: -okzo-acento }`. |
| Sol 1 / Sonnet 1 (listener de altura y contraseña en memoria) | El listener de altura se guarda en un campo y se retira en `cerrar()` junto con el de foco: el diálogo cerrado se libera. `AutorizacionDialogo` borra la contraseña en **toda** salida (`alCerrar`) y justo tras validarla. |
| Sol 2 (importe mostrado ≠ guardado) | `devolver(folio, cantidades, importeRevisado, autorizacion)`: dentro de la transacción, si el recalculado no coincide se lanza `ReembolsoDesactualizadoException` **antes** de consumir la autorización; la pantalla recarga la venta y explica. (La variante sin importe queda package-private, solo para pruebas del servicio.) |
| Sol 3 / Sonnet 3 (aviso viejo con F2) | El aviso se borra en `agregarDirecto` cuando se agrega con éxito el primer renglón (escaneo, búsqueda o peso); un código desconocido ya no lo borra. |
| Sol 4 (turno cerrado desde otra ventana) | `TurnoService.SinTurnoException`. `CajaController.intentar` la atrapa: con el ticket vacío y sin diálogo abierto, ofrece la apertura ahí mismo. Granel revisa el turno antes de pedir el peso. |
| Sonnet 2 (Cerrar sesión de la apertura que no sale) | `Navegador.cerrarSesion()` devuelve si salió; la apertura ya no se cierra antes: si no salió, sigue abierta con un mensaje. |
| Encontrado al probar | (a) El escaneo vaciaba el código **antes** de agregar y el agregado de piezas tenía su propio `intentar`: un rechazo (sin turno, alcohol fuera de horario) perdía el código pese al comentario. Ahora se vacía solo tras agregar. (b) El `ScrollPane` del diálogo calculaba su altura sin ancho y recortaba diálogos cortos con texto en dos líneas (la apertura): se le da la altura real del contenido. (c) El desplazamiento por foco solo actúa si el campo no se ve (el foco inicial ya no esconde la fila del folio). |
