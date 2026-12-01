VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `CobroDialogo.java:74`, `CobroDialogo.java:141`, `CobroDialogo.java:200` — «Agregar pago» puede finalizar la venta. La captura `7b-caja-cobro` muestra ese botón habilitado con Efectivo seleccionado, monto vacío y «Finalizar venta» deshabilitado. En ese estado, pulsar «Agregar pago» registra el efectivo exacto y cierra la venta. Si el saldo ya está cubierto, el mismo botón finaliza con los pagos anteriores, aunque se haya escrito otro monto.  
   Por qué importa: Una acción que el cajero usa para preparar o revisar el cobro puede emitir un folio, descontar inventario y registrar efectivo antes de recibirlo.  
   Sugerencia: Hacer que «Agregar pago» solo actualice la lista. Conservar el atajo de efectivo exacto en el Enter del campo de monto y deshabilitar «Agregar pago» cuando el saldo llegue a cero.

2. [MEDIA] `CajaController.java:357`, `barra-superior.fxml:17`, `AperturaDialogo.java:40` — La apertura obligatoria deja habilitados «Apariencia» y «Cerrar sesión». Se puede salir del diálogo hacia el asistente sin abrir la caja, aunque la excepción prevista para esa pantalla es «Cerrar sesión».  
   Por qué importa: El foco sale de la apertura por una acción ajena al turno y la pantalla obligatoria queda pendiente mientras el cajero cambia sus preferencias.  
   Sugerencia: Ofrecer «Cerrar sesión» dentro de la apertura y deshabilitar toda la barra superior mientras esté abierta.

3. [MEDIA] `DevolucionDialogo.java:126`, `AutorizacionDialogo.java:25`, `DevolucionDialogo.java:145` — La autorización de una devolución identifica el folio, pero omite los productos, las cantidades elegidas y el importe. Caja muestra cuánto entregar solo después de guardar la devolución.  
   Por qué importa: El jefe puede autorizar una salida de efectivo sin poder revisar cuánto dinero está aprobando ni detectar una cantidad mal capturada.  
   Sugerencia: Mostrar al jefe los productos, las cantidades y el importe antes de pedir la contraseña. Obtener el importe con el mismo cálculo del servicio, incluido el redondeo acumulado de granel, y conservar la validación transaccional al aplicar la devolución.

4. [MEDIA] `CajaController.java:133`, `CajaController.java:159`, `CajaController.java:305`, `CajaController.java:331` — El aviso de la operación anterior sigue visible al escanear productos para una venta nueva. El escaneo limpia los errores, pero conserva mensajes como «Entrega $… en efectivo al cliente» o el cambio del folio anterior.  
   Por qué importa: Una instrucción de entregar dinero puede aparecer al lado del total de otro cliente sin que la pantalla indique a qué devolución corresponde.  
   Sugerencia: Mantener el resultado visible al volver al escaneo, identificar la devolución por folio y retirar el aviso cuando empiece la siguiente operación.

## Choques con el resto del proyecto

La apertura contradice el confinamiento del foco y la salida explícita definidos en `contexto/04-ux-seguridad.md:4`. El cobro comparte la acción de agregar un pago con la de finalizar, aunque `contexto/05-modulos.md:75` reserva el cierre rápido para el Enter de efectivo exacto.

## Lo que está bien

- Caja repinta la tabla antes de seleccionar el renglón escaneado. Las flechas permiten cambiar de renglón sin salir del campo de escaneo y F4 abre el detalle de ventas por teclado. `CajaController.java:180`, `CajaController.java:196`, `VentasDelDiaDialogo.java:28`.
- El cierre de sesión conserva el callback cuando falla la pausa. El corte exige una confirmación con contado, esperado y diferencia, y vuelve a cargar el resumen si el servicio detecta un cambio. `Navegador.java:75`, `CorteDialogo.java:99`, `CorteDialogo.java:113`.
- Devolución invalida el folio anterior y comprueba las cantidades disponibles antes de pedir la contraseña. El servicio valida y consume la autorización antes de registrar el reembolso. Cobro usa el cálculo del servicio para saldo y cambio, y el servicio vuelve a validar el alcohol antes de guardar. `DevolucionDialogo.java:35`, `DevolucionDialogo.java:112`, `DevolucionService.java:93`, `CobroDialogo.java:182`, `VentaService.java:285`.

Revisión estática del código, las pruebas fuente y las capturas adjuntas. Maven quedó sin ejecutar.