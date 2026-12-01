# Sección B (Caja: pantalla) · Resumen de revisión — APROBADO

| Ronda | Astra (interfaz) | Sol (UX y seguridad) | Sonnet (código) |
|-------|------------------|----------------------|-----------------|
| 1 | Cambios (5 hallazgos + choque del velo gris) | Cambios (2 alta, 8 media) | Cambios |
| 2 | Cambios (2 media, 1 baja) | Cambios (1 alta, 3 media) | **Aprobado** |
| 3 | Cambios (1 media, 2 baja) | Cambios (1 alta, 3 media) | Cambios (1 media, 1 baja) |
| 4 | **Aprobado** | Cambios (4 media) | **Aprobado** (3 baja, corregidos) |
| 5 | — | Cambios (2 media) | **Aprobado** (3 baja, corregidos) |
| 6 | — | Cambios (2 media) | **Aprobado** (1 baja, corregido) |
| 7 | — | Cambios (1 media, 1 baja) | **Aprobado** (1 baja: retroceso de foco, corregido) |
| 8 | — | **Aprobado** (1 baja, corregido y verificado por Sonnet) | **Aprobado** (2 baja, corregidos) |
| 9 / final | — | — | **Aprobado** (sin hallazgos; verificación del último cambio aprobada) |

## Lo más importante que cambió gracias a la revisión
- **Diálogos:** foco confinado al de arriba (lo de abajo y la barra superior se deshabilitan); al cerrar uno anidado,
  el foco vuelve a `enfoqueInicial()` del de abajo; cuerpo desplazable que sigue al foco, tarjeta a la medida del
  contenido (máx. 92 %); listeners retirados al cerrar; `alCerrarPropio()` para limpiezas que nadie puede pisar.
- **Cobro:** «Agregar pago» solo agrega; efectivo exacto con un solo Enter; la ayuda dice qué hará Enter.
- **Teclado y táctil:** flechas para elegir renglón, F4 ventas, F10 corte, botón Quitar; atajos en varias filas.
- **Devolución:** validación antes de molestar al jefe; el jefe ve productos, cantidades e importe; se guarda solo
  si el importe es el que vio (`ReembolsoDesactualizadoException`, sin gastar la autorización); recarga conservando
  lo capturado ante cambios de otra ventana; exclusiones confirmadas, nunca silenciosas.
- **Seguridad:** la contraseña del jefe se borra antes de validarla y en toda salida; corte con confirmación
  explícita; cierre de sesión que no se concreta si la venta no se pudo pausar.
- **Dos ventanas:** turno cerrado o abierto desde otra ventana (`SinTurnoException`, `TurnoYaAbiertoException`),
  ofreciendo la apertura ahí mismo y conservando el código escaneado.
- **Encontrado al probar (no por los revisores):** el escaneo borraba el código antes de agregar; la columna lateral
  no cabía a 1000 × 640 con letra 20 táctil; el `ScrollPane` recortaba diálogos cortos con texto en dos líneas.

Pruebas al cierre: 112 (suite completa dos veces seguidas, sin fallos). Capturas de referencia: `target/capturas/7-*`, `8-*`.
