# 04 · Experiencia de uso (UX) y seguridad

## Principios de UX en caja
1. **Teclado primero.** Todo lo frecuente se hace sin ratón. Atajos fijos:
   F2 buscar · F3 cantidad o peso · F6 pausar · F7 reanudar · F8 cancelar · F9 devolución · F12 cobrar ·
   Esc cerrar diálogo · Enter confirmar · Supr quitar línea.
2. **El foco vuelve al campo de escaneo** después de cada acción, para que el lector siempre funcione.
3. **Velocidad:** escanear el mismo producto suma una pieza; cobrar exacto en efectivo es un solo Enter.
4. **Confirmar lo destructivo** (cancelar venta, quitar varias líneas, cerrar turno) y explicar la consecuencia.
5. **Retroalimentación inmediata:** al escanear se resalta la línea agregada; si un código no existe,
   el mensaje lo dice y el campo queda listo para otro intento.
6. **Nada de callejones sin salida:** todo diálogo se cierra con Esc y se puede volver atrás.
7. El cajero ve siempre: total, número de artículos, ventas en pausa y quién atiende.
8. Mensajes cortos, en español, que digan qué pasó y qué hacer.
9. Funciona igual con ratón, teclado o pantalla táctil (densidad táctil).

## Reglas de seguridad
1. **PIN y contraseñas** solo como hash BCrypt (costo 10). Nunca en texto plano, logs ni en la sesión.
2. **Bloqueo** de 30 s tras 5 intentos fallidos por usuario.
3. **Autorización del jefe** (su contraseña) para: cancelar una venta completa, devoluciones,
   ajustes de inventario hechos desde caja y reabrir un turno. Se valida **en el servicio**.
4. **Roles en el servicio:** las operaciones de administración verifican que la sesión sea de jefe.
5. **SQL parametrizado** siempre; validación de todos los datos de entrada en el servicio.
6. **Transacciones** para todo lo que toca varias tablas (cobro, devolución, corte, entradas de inventario).
7. **Bitácora de auditoría** para eventos sensibles: líneas quitadas, cancelaciones, devoluciones,
   ajustes de inventario, cambios de precio, altas y bajas de usuarios, cortes con diferencia.
8. **Dinero exacto:** centavos enteros; el cambio nunca es negativo; tarjeta y transferencia no generan cambio.
9. **Alcohol:** el bloqueo por horario y ley seca se valida al agregar **y otra vez al cobrar**.
10. **No borrar historia:** usuarios y productos con movimientos se desactivan, no se eliminan.
11. Los errores técnicos se registran en consola, pero al usuario se le muestra un mensaje genérico, sin rutas ni SQL.
12. La sesión se cierra al cerrar sesión; el login nunca queda en pantalla completa atrapado.
