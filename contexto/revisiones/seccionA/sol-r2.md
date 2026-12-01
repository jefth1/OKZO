VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `AuthService.java:135`, `AuthService.java:194` — La autorización del jefe queda vinculada al ID del usuario. Si ese usuario cierra sesión y vuelve a entrar antes del vencimiento, la autorización pendiente sigue siendo válida. `Sesion.java:26`, `Sesion.java:32`.  
   Por qué importa: Una nueva sesión del mismo cajero puede cancelar o devolver con una autorización emitida en la sesión anterior. La prueba cambia de usuario y deja este caso sin cubrir. `CajaReglasTest.java:75`.  
   Sugerencia: Vincular la autorización a un identificador nuevo en cada inicio de sesión y exigir una sesión activa al emitirla. Cubrir el cierre y reingreso del mismo usuario.

2. [ALTA] `VentaService.java:91`, `VentaService.java:134`, `Ticket.java:113`, `Ticket.java:126` — Quitar el último renglón de una venta reanudada vacía el ticket y deja su registro en `REANUDADA`. El ticket vacío admite reanudar otra venta, que reemplaza el ID de origen en memoria.  
   Por qué importa: La primera venta queda fuera de la lista de pausadas y sigue bloqueando el corte. Si se ejecuta la recuperación, reaparece con los renglones originales, incluido el que ya se quitó y quedó auditado. `VentaDAOSQLite.java:59`, `VentaDAOSQLite.java:93`, `VentaDAOSQLite.java:122`, `TurnoService.java:103`.  
   Sugerencia: Encauzar la eliminación del último renglón de una reanudada por la cancelación autorizada y resolver el registro en la misma transacción. Impedir que se cargue otra venta mientras el ticket conserve un origen pendiente.

3. [ALTA] `VentaService.java:159`, `VentaService.java:315`, `VentaDAOSQLite.java:93`, `VentaDAOSQLite.java:104` — La recuperación libera todas las reanudadas del turno, incluidas las que otra instancia todavía tiene abiertas. La resolución posterior identifica la venta solo por ID y estado.  
   Por qué importa: Si la segunda instancia vuelve a tomar esa venta, ambas conservan un ticket con el mismo ID. La primera puede resolver el registro que ahora usa la segunda. Si ambas habían hecho cambios, solo se conservan los de la instancia que resuelve primero.  
   Sugerencia: Distinguir una reanudación abandonada de una activa. Si se admiten dos instancias, identificar cada toma y comprobar ese identificador al cobrar, pausar o cancelar. Comunicar al cajero con un mensaje de negocio si perdió la toma.

4. [ALTA] `VentaService.java:220`, `VentaService.java:228`, `ReglaAlcoholService.java:36` — La regla de alcohol consulta el reloj por renglón. La venta se fecha con otra lectura, después de recorrer el ticket.  
   Por qué importa: Un cobro que cruza el fin del horario entre ambas lecturas puede quedar registrado a las 22:00 o después, aunque el fin se define como excluyente. `ReglaAlcoholService.java:63`.  
   Sugerencia: Tras releer el catálogo, tomar una sola hora de cobro y usarla para validar el horario y la ley seca de toda la venta y para fecharla.

5. [MEDIA] `VentaService.java:78`, `VentaService.java:84`, `Ticket.java:106`, `Ticket.java:172` — Al reducir el peso con F3, la bitácora se escribe antes de validar el importe resultante.  
   Por qué importa: A $1.00/kg, un renglón de 6 g vale un centavo. Si se intenta reducir a 4 g, el servicio rechaza el importe redondeado a cero y conserva los 6 g, pero la bitácora registra que se redujo a 4 g.  
   Sugerencia: Preparar y validar el renglón completo antes de registrar la reducción. Aplicar el cambio en memoria después de guardar la bitácora.

6. [MEDIA] `VentaService.java:35`, `VentaService.java:270`, `Ticket.java:25` — Caja admite tickets de hasta $1,000,000.00, pero limita cada pago a $100,000.00, incluido el efectivo exacto.  
   Por qué importa: Para un ticket válido de $125,000.00, Enter con el campo vacío no puede confirmar el efectivo exacto en un solo paso. El cajero tendría que dividir en varios registros una sola entrega de efectivo. `contexto/05-modulos.md:54`.  
   Sugerencia: Alinear el límite del pago exacto con el total máximo del ticket y cubrir el caso en una prueba de servicio.

7. [MEDIA] `VentaService.java:214`, `VentaService.java:254`, `VentaService.java:266`, `Caja.java:43`, `VentaDAOSQLite.java:167` — La validación trata una lista nula como vacía, pero el DAO recibe la lista original. Tampoco se rechazan explícitamente un pago nulo o un método ausente.  
   Por qué importa: Un ticket de $0.00 con lista nula pasa la validación y falla al guardar. Un pago sin método que cubre el saldo también puede llegar al DAO y lanzar `NullPointerException`, sin indicarle al cajero qué corregir.  
   Sugerencia: Normalizar los pagos una sola vez y usar la misma lista para validar y guardar. Rechazar entradas incompletas con `ValidacionException`.

## Choques con el resto del proyecto

`TurnoService.abierto()` y `exigirAbierto()` exponen el registro completo del turno abierto, incluido el fondo inicial y quién lo abrió, sin verificar la sesión. `resumen()` sí exige un usuario activo. Aplicar la misma comprobación a las consultas públicas del turno. `TurnoService.java:49`, `TurnoService.java:54`, `TurnoService.java:78`, `Caja.java:51`.

## Lo que está bien

- El cobro agrupa folio, detalle, pagos y movimientos de inventario en una transacción. La prueba fuente de fallo intermedio comprueba la reversión de las existencias y la reutilización del folio. `VentaService.java:217`, `VentaDAOSQLite.java:136`, `CajaReglasTest.java:283`.
- La devolución calcula el reembolso acumulado y permite registrar el resto a granel de $0.00. Reembolso, reintegro y bitácora con ID del jefe se guardan juntos. `DevolucionService.java:75`, `DevolucionService.java:94`, `DevolucionService.java:117`, `V3__caja.sql:116`.
- El corte compara el efectivo esperado vigente con el confirmado y calcula la diferencia contra el contado. El detalle por folio incluye pagos y cambio. `TurnoService.java:95`, `TurnoService.java:130`, `VentaDAOSQLite.java:240`, `VentaDAOSQLite.java:277`.

Revisión estática del código y de las pruebas fuente. La suite de Maven quedó sin ejecutar.