VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `CajaController.java:433` — «Quitar del ticket» reemplaza el aviso de precios cambiados. En el caso de la captura 16a, al quitar el refresco desaparece el aviso de que la leche pasó de $29.50 a $31.00. El total sigue usando $29.50.
   Por qué importa: El cajero pierde la comparación justo cuando vuelve a la caja para decidir qué precio aplicar.
   Sugerencia: Mantener visible el aviso de precios de los renglones restantes junto con la confirmación de lo que se quitó.

2. [MEDIA] `CajaController.java:379` — La instrucción «quítalo y vuelve a agregarlo» falla si el producto con precio nuevo es el único renglón de la venta reanudada. `VentaService.java:128` protege ese último renglón y remite a cancelar con autorización.
   Por qué importa: Una venta pausada de un solo producto muestra una instrucción que el cajero no puede seguir en el orden indicado.
   Sugerencia: Indicar que primero agregue el producto al precio vigente y después quite el renglón anterior. `Ticket.java:98` conserva ambos renglones separados cuando sus precios difieren.

3. [MEDIA] `CajaController.java:479` — Después de «Volver» en la captura 16c, F12 y el botón «Cobrar» abren la captura de pagos aunque Caja ya detectó que ningún renglón se puede cobrar. Al abrir el diálogo se limpia el aviso (`CajaController.java:643`) y el rechazo llega al finalizar (`CobroDialogo.java:279`, `VentaService.java:333`).
   Por qué importa: El cajero puede pedir al cliente el total y capturar pagos antes de descubrir que debe corregir o pausar la venta.
   Sugerencia: Comprobar la disponibilidad al entrar a Cobrar y volver a ofrecer las opciones de G2c si quedan renglones no disponibles. Mantener la validación al finalizar.

4. [MEDIA] `CajaController.java:430` — Una sola confirmación para quitar varios renglones ejecuta una transacción por renglón. Cada llamada registra la baja y modifica el ticket antes de pasar a la siguiente (`VentaService.java:124`). Si una baja falla después de otra exitosa, el lote queda a medias y aparece un error genérico.
   Por qué importa: El ticket y su total pueden haber cambiado pese al error, y el cajero tiene que deducir qué se quitó antes de reintentar.
   Sugerencia: Quitar el lote mediante una operación de servicio que valide la toma y los renglones, registre todas las bajas en una sola transacción y actualice el ticket tras confirmarla.

## Choques con el resto del proyecto

La instrucción de quitar primero choca con la protección del último renglón reanudado. La entrada al cobro con renglones que Caja ya sabe que rechazará retrasa la corrección prevista en G2.5. `contexto/05-modulos.md:18`, `contexto/05-modulos.md:512`.

## Lo que está bien

- La revisión del catálogo se hace en la misma transacción que toma la venta. Los precios del ticket siguen congelados en centavos y el cobro vuelve a comprobar disponibilidad, unidad y alcohol. `VentaService.java:205`, `VentaService.java:225`, `VentaService.java:330`.
- «Dejar en pausa» recibe el foco inicial y Enter. La cancelación pasa por el servicio, que verifica la sesión, la toma y la autorización del jefe y registra el evento en bitácora. `VentaSinProductosDialogo.java:33`, `VentaSinProductosDialogo.java:61`, `VentaService.java:273`.
- Revisión estática del commit `cb6b7b1` con las capturas adjuntas. Sin ejecución de Maven.