# 04 · Experiencia de uso (UX) y seguridad

## Principios de UX en caja
1. **Teclado primero.** Todo lo frecuente se hace sin ratón. Atajos fijos en Caja:
   (los de Abarrotes Punto de Venta desde la 1.2.2) F1 ventas · F2 clientes · F3 productos · F4 inventario · Ins varios ·
   Ctrl+P artículo común · F10 buscar · F11 mayoreo · F7 entradas · F8 salidas · Supr borrar artículo · F5 cambiar de
   ticket · F6 pendiente · F9 ventas del día y devoluciones · F12 cobrar (F1 con ticket, F2 sin ticket, F4 nota) ·
   Ctrl+Supr eliminar el ticket · Ctrl+R reimprimir · Ctrl+T corte · Ctrl+D proveedores · Ctrl+G configuración · Ctrl+Q salir ·
   ↑↓ elegir renglón · + y − cantidad · Esc cerrar diálogo · Enter confirmar.
   Cada atajo tiene su botón, siempre a la vista y con la tecla dibujada (1.2.4).
   Los botones pasan a otra fila si falta ancho (nunca se abrevian).
   Con un diálogo abierto, el foco queda **confinado** a él (lo de abajo se deshabilita) y, al cerrarse un diálogo
   anidado, vuelve al de abajo. La apertura de caja no se cierra con Esc: su salida es su propio botón
   "Cerrar sesión" (la barra superior queda bloqueada con cualquier diálogo abierto).
2. **El foco vuelve al campo de escaneo** después de cada acción, para que el lector siempre funcione.
3. **Velocidad:** escanear el mismo producto suma una pieza; cobrar exacto en efectivo es un solo Enter.
4. **Confirmar lo destructivo** (cancelar venta, quitar varias líneas, cerrar turno) y explicar la consecuencia.
   El cierre de turno pide confirmación explícita con contado, esperado y diferencia.
5. **Retroalimentación inmediata:** al escanear se resalta la línea agregada; si un código no existe,
   el mensaje lo dice y el campo queda listo para otro intento.
6. **Nada de callejones sin salida:** todo diálogo se cierra con Esc y se puede volver atrás.
7. El cajero ve siempre: total, número de artículos, ventas en pausa y quién atiende.
8. Mensajes cortos, en español, que digan qué pasó y qué hacer.
9. Funciona igual con ratón, teclado o pantalla táctil (densidad táctil).
10. **Un número y Enter nunca agrega un producto** si ya hay algo en la lista: es la cantidad del renglón elegido (1.2.4).
11. **Los errores de una persona se preguntan, no se guardan en silencio** (1.2.4): lo que parece un dedazo se explica con sus
    cifras y otro Enter lo acepta (`Dialogo.confirmado`); lo que manda el lector con una ventana abierta nunca queda como
    dinero, cantidad o nombre; una tecla sostenida vale una vez; lo escaneado que no entró suena y no se olvida.
12. **Un Enter de más nunca cuesta dinero** (1.2.5): lo que Enter acepta sin haber escrito nada es lo exacto o lo seguro. Un
    dinero que falta no se propone como ya recibido.

## Reglas de seguridad
1. **PIN y contraseñas** solo como hash BCrypt (costo 10). Nunca en texto plano, logs ni en la sesión.
2. **Bloqueo** de 30 s tras 5 intentos fallidos por usuario.
3. **Autorización del jefe** (su contraseña) para: cancelar una venta completa, devoluciones y reabrir un turno.
   Se valida **en el servicio**. Un ajuste de inventario lo hace el jefe o un cajero con el permiso «Ajustar
   existencias» (1.0.1). El permiso que dio el jefe es la autorización: no se pide su contraseña, y la bitácora guarda
   al cajero y el motivo.
4. **Roles y permisos en el servicio:** las operaciones de administración verifican que la sesión sea de jefe. Lo que
   el jefe delega a un cajero (ver productos, entradas, proveedores, ajustes, altas, precios) se exige con
   `Permisos.exigir(Permiso)`, leído de la base dentro de la transacción. Así, quitar un permiso vale al instante.
   Sin «Cambiar precios y costos», el servicio no le entrega costos al cajero.
5. **SQL parametrizado** siempre; validación de todos los datos de entrada en el servicio.
6. **Transacciones** para todo lo que toca varias tablas (cobro, devolución, corte, entradas de inventario).
7. **Bitácora de auditoría** para eventos sensibles: líneas quitadas, cancelaciones, devoluciones,
   ajustes de inventario, cambios de precio, altas y bajas de usuarios, cortes con diferencia.
8. **Dinero exacto:** centavos enteros; el cambio nunca es negativo; tarjeta y transferencia no generan cambio.
9. **Alcohol:** el bloqueo por horario y ley seca se valida al agregar **y otra vez al cobrar**.
10. **No borrar historia:** usuarios y productos con movimientos se desactivan, no se eliminan.
11. Los errores técnicos se registran en consola, pero al usuario se le muestra un mensaje genérico, sin rutas ni SQL.
12. La sesión se cierra al cerrar sesión; el login nunca queda en pantalla completa atrapado.
