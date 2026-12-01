VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `src/main/java/com/pos/core/service/Autorizacion.java:22` — El constructor es accesible a cualquier clase del paquete `core.service`. Los servicios que consumen la autorización solo comprueban que el jefe indicado siga activo. `VentaService.java:142`, `DevolucionService.java:66`.  
   Por qué importa: El servicio que ejecuta la operación no tiene garantía de que la autorización provenga de una verificación de contraseña. Además, una autorización pendiente sigue siendo válida después de cambiar de sesión y en el instante exacto en que cumple dos minutos. `Autorizacion.java:38`, `AuthService.java:133`.  
   Sugerencia: Restringir la emisión a `AuthService`, vincular la autorización a la sesión y a la operación confirmada, y rechazarla desde el instante de vencimiento.

2. [ALTA] `src/main/java/com/pos/core/service/VentaService.java:60` — Al agregar, el servicio toma del `Producto` que recibe el estado activo, la clasificación de alcohol y el precio. Al cobrar, valida el horario con la clasificación guardada en el renglón. `VentaService.java:191`.  
   Por qué importa: Si el catálogo corrige la clasificación de un producto mientras un ticket está abierto o pausado, Caja puede cobrarlo como mercancía común durante la ley seca. Un resultado de búsqueda desactualizado también permite agregar un producto desactivado o congelar un precio anterior.  
   Sugerencia: Releer el producto por ID al agregar y congelar el precio vigente en ese momento. Al cobrar, comprobar la clasificación de alcohol del catálogo dentro de la transacción y conservar el precio congelado.

3. [ALTA] `src/main/java/com/pos/core/service/DevolucionService.java:118` — El redondeo de una devolución parcial puede agotar el importe antes de reintegrar todo el peso. La siguiente devolución se rechaza si su importe es cero. `V3__caja.sql:113`, `V3__caja.sql:121`.  
   Por qué importa: Con 13 g a $1.00/kg se cobra un centavo. Devolver primero 6 g reembolsa ese centavo y deja 7 g disponibles que el servicio ya no permite reintegrar. El historial y las existencias quedan incompletos si el cliente trae el resto.  
   Sugerencia: Calcular el reembolso como la diferencia entre el importe acumulado que corresponde al peso devuelto y lo ya reembolsado. Permitir registrar cantidades cuyo reembolso sea de cero centavos y cubrir ese caso en la prueba de devoluciones a granel.

4. [ALTA] `src/main/java/com/pos/core/service/Ticket.java:33` — La suma de importes usa `long` sin comprobar desbordamiento. El cobro usa ese total y persiste los importes de cada línea por separado. `VentaService.java:184`, `VentaDAOSQLite.java:251`, `V3__caja.sql:34`.  
   Por qué importa: Incluso si cada línea es representable, la suma puede desbordarse a un valor positivo menor y pasar las validaciones de cobro y de la base. Se registraría una venta cuyo total no corresponde al detalle.  
   Sugerencia: Validar los límites de los importes y usar aritmética comprobada al calcular el total y los saldos. Convertir un exceso en un mensaje de negocio antes de guardar la venta.

5. [ALTA] `src/main/java/com/pos/core/service/TurnoService.java:70` — El resumen lee los componentes del corte en consultas separadas. `cerrar` recibe únicamente el contado y recalcula contra el turno abierto en ese momento. El ticket en memoria tampoco conserva su turno. `TurnoService.java:80`, `TurnoService.java:101`, `Ticket.java:23`, `VentaService.java:188`.  
   Por qué importa: Una venta o devolución entre la vista previa y la confirmación puede cambiar la diferencia que se guarda. Si otra instancia cierra y abre Caja en ese intervalo, el contado puede aplicarse al turno siguiente. Un ticket que siga abierto también puede cobrarse en ese turno.  
   Sugerencia: Obtener un resumen coherente en una transacción, vincular el ticket al turno y exigir en el cierre el ID del turno y el estado que confirmó el cajero. Si hubo cambios, mostrar el resumen actualizado y pedir confirmación de nuevo.

6. [ALTA] `src/main/java/com/pos/core/service/VentaService.java:126` — Reanudar elimina la venta pausada y confirma el borrado antes de cargar los renglones en memoria. `VentaService.java:131`, `VentaDAOSQLite.java:81`.  
   Por qué importa: Si la aplicación se interrumpe después de reanudar y antes de cobrar o volver a pausar, se pierde una venta que ya estaba guardada. Tampoco queda disponible para recuperarla al reiniciar.  
   Sugerencia: Conservar la venta recuperable mientras esté reanudada, impedir que dos instancias la tomen a la vez y resolver su registro en la misma transacción que la cobra, vuelve a pausar o cancela.

7. [MEDIA] `src/main/java/com/pos/core/service/VentaService.java:223` — El cobro compara tarjeta y transferencia acumuladas con el total completo, aunque el módulo exige compararlas con el saldo restante. `contexto/05-modulos.md:42`.  
   Por qué importa: En una venta de $100, el servicio admite $80 en efectivo seguidos de $50 en tarjeta y devuelve $30 en efectivo, aunque solo quedaban $20 por cobrar.  
   Sugerencia: Validar cada pago contra el saldo en el orden en que se agregó. Usar el mismo cálculo para mostrar el restante y el cambio antes de confirmar.

8. [MEDIA] `src/main/java/com/pos/core/service/VentaService.java:217` — Cobrar siempre exige al menos un pago positivo, aunque el total pueda ser cero por precio o redondeo. `Unidad.java:32`, `V3__caja.sql:34`, `V3__caja.sql:99`.  
   Por qué importa: El efectivo exacto queda bloqueado para esos tickets. Si se registra un pago positivo, el sistema devuelve todo como cambio y deja un pago que no hacía falta.  
   Sugerencia: Definir el tratamiento del total cero. Si se admite, permitir confirmarlo sin pago y con cambio cero. Si se excluye, informar el motivo al capturar el producto o el peso.

9. [MEDIA] `src/main/java/com/pos/core/service/Ticket.java:59` — Al agregar un producto por pieza que ya está en el ticket, se valida la suma de cantidades y se omite validar la cantidad recibida. `VentaService.java:70` sí audita las reducciones realizadas por F3.  
   Por qué importa: Una cantidad negativa puede reducir un renglón desde la operación de agregar, sin dejar el evento de auditoría exigido para una reducción.  
   Sugerencia: Validar la cantidad recibida antes de combinarla con el renglón y mantener todas las reducciones en el flujo auditado.

10. [MEDIA] `src/main/java/com/pos/core/service/VentaService.java:78` — Reducir o quitar una línea modifica el ticket antes de escribir la bitácora. `VentaService.java:88`.  
    Por qué importa: Si falla la escritura, se informa un error aunque el ticket ya cambió. El cajero puede repetir la acción sobre otro renglón y la modificación anterior queda sin registrar.  
    Sugerencia: Validar y preparar el cambio, registrar el evento y actualizar el ticket solo tras confirmar que se guardó.

11. [MEDIA] `src/main/java/com/pos/core/service/VentaService.java:117` — Las consultas de pausadas y ventas del turno solo comprueban que haya un turno abierto. El resumen de corte y la consulta por folio también omiten verificar una sesión activa. `VentaService.java:208`, `TurnoService.java:49`, `TurnoService.java:70`, `DevolucionService.java:51`.  
    Por qué importa: Los servicios devuelven notas de ventas, detalle de compras o cifras de caja después de cerrar sesión.  
    Sugerencia: Exigir un usuario activo en las consultas de Caja que exponen datos operativos.

12. [MEDIA] `src/main/java/com/pos/core/service/TurnoService.java:120` — El límite de $100,000 se aplica al efectivo contado, pero el servicio permite acumular más efectivo durante el turno. `VentaService.java:227`, `TurnoService.java:101`.  
    Por qué importa: Si el cajón supera ese monto, el cajero tiene que capturar una cifra inferior a la que contó para cerrar el turno. Eso deja un faltante artificial.  
    Sugerencia: Permitir registrar el efectivo realmente contado. Si se usa un aviso para detectar errores de captura, permitir confirmar la cifra.

13. [MEDIA] `src/main/java/com/pos/core/dao/VentaDAOSQLite.java:213` — La única consulta de detalle por folio devuelve el total y los renglones, pero omite los pagos y el cambio. `src/main/java/com/pos/core/model/Caja.java:127`.  
    Por qué importa: En «Ventas del día» se pueden mostrar los nombres de los métodos, pero al abrir una venta combinada no hay forma de consultar cuánto se recibió por cada método ni cuánto cambio se entregó.  
    Sugerencia: Exponer el desglose de pagos y el cambio en el detalle de la venta.

## Choques con el resto del proyecto

- La arquitectura exige que la bitácora conserve el ID del jefe autorizante. Las dos cancelaciones guardan su nombre en texto libre. La devolución conserva el ID en su propia tabla, pero su evento de bitácora también registra solo el nombre. Un cambio de nombre dificulta atribuir los eventos históricos. `contexto/02-arquitectura.md:44`, `VentaService.java:146`, `VentaService.java:164`, `DevolucionService.java:87`, `DevolucionService.java:94`.
- La Sección A exige un movimiento por cada cambio de existencias. `ProductoDAO.insertar` admite un saldo inicial distinto de cero y lo guarda sin movimiento. La ruta ya se usa en la preparación de las pruebas. Antes de reutilizarla en Productos, el alta con stock inicial debe registrar su entrada en la misma transacción. `contexto/05-modulos.md:17`, `ProductoDAOSQLite.java:76`, `ProductoDAOSQLite.java:89`, `CajaPrueba.java:67`.

## Lo que está bien

- El cobro agrupa folio, venta, renglones, pagos y movimientos en una transacción. La devolución relee las cantidades pendientes dentro de su transacción y guarda reembolso, reintegro y auditoría juntos. `VentaService.java:188`, `DevolucionService.java:67`.
- La base impide dos turnos abiertos. El corte bloquea el cierre cuando quedan ventas pausadas y calcula el efectivo esperado descontando cambio y devoluciones. `V3__caja.sql:58`, `TurnoService.java:85`, `TurnoService.java:101`.
- La autorización del jefe comparte el bloqueo persistente del inicio de sesión y confirma los intentos fallidos antes de devolver el rechazo. `AuthService.java:103`, `AuthService.java:123`, `AuthService.java:173`.

Revisión estática del código y de las pruebas fuente. La suite de Maven quedó sin ejecutar.