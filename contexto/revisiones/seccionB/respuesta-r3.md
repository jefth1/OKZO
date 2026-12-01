# Respuesta de Opus · seccionB · ronda 2 de Astra y Sol, ronda 3 de Sonnet

Pruebas: **110**, todas pasan (dos corridas seguidas). Nueva: `CajaReglasTest.elReembolsoSeCalculaSinGuardarConElMismoRedondeo`;
`VistasTest.cajaFlujosDeTeclado` ahora comprueba además que la vista de la devolución larga sigue al foco.

| Hallazgo | Corrección |
|----------|------------|
| Astra 1 / Sol 1 («Agregar pago» finalizaba) | El botón **solo agrega** pagos y se deshabilita cuando el total ya está cubierto. Finalizan «Finalizar venta» o el Enter del campo de monto. El efectivo exacto con un solo Enter se conserva (monto vacío, sin pagos previos) y se indica junto al campo: «Enter con el monto vacío cobra todo en efectivo exacto». |
| Astra 2 (diálogo de peso alto, aviso lejos) | La tarjeta mide **lo que su contenido** y como máximo el 92 % de la pantalla (`computeMaxHeight` = min(pref, 92 %)); el desplazamiento aparece solo al llegar al máximo. El mensaje ahora dice la condición: «El peso debe ser mayor que cero, por ejemplo 0.350 kg.» |
| Astra 3 («Alcohol» pierde el acento al seleccionar) | `.table-row-cell:selected .etiqueta-alcohol` conserva `-okzo-acento`. `ContrasteTest` revisa ahora acento sobre `superficie-2` (renglón elegido); se oscureció el acento de Primavera, Verano e Invierno claros (`#467335`, `#BC3451`, `#94527F`) para pasar ≥ 4.5. |
| Sol 2 (apertura dejaba la barra habilitada) | La barra superior se bloquea con **cualquier** diálogo, incluida la apertura, que trae su propio botón **«Cerrar sesión»**. |
| Sol 3 (el jefe autorizaba sin ver el importe) | Nuevo `DevolucionService.calcularReembolso` (sin escribir, mismas validaciones y redondeo acumulado que `devolver`). La autorización muestra productos, cantidades e importe a entregar. La validación transaccional al aplicar no cambia. |
| Sol 4 (aviso viejo junto a una venta nueva) | El aviso de devolución nombra el **folio**, y el aviso (cambio o devolución) se borra al escanear el primer producto de la siguiente venta. |
| Sonnet 1 (el desplazamiento no seguía al foco) | `Dialogo` escucha `focusOwner` mientras está abierto: si el foco entra al cuerpo, la vista se desplaza hasta el campo (`Controles.desplazarHasta`). Cubre Tab, `senalar` del campo inválido y `enfoqueInicial`. Probado en `cajaFlujosDeTeclado`. |
| Sonnet 2 (excepción no prevista al cerrar sesión) | `Caja.alSalir` atrapa cualquier `RuntimeException`: la registra en consola, muestra un mensaje claro al cajero y no cierra sesión. |
