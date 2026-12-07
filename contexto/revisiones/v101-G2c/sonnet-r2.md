# G2c · Revisión de código · Sonnet · ronda 2 (verificación)

Alcance: las correcciones de mis notas de r1, en `respuesta-r1.md` (lectura; sin Maven ni cambios).

## Verificación

- **`mismosRenglones`**: se guardan, al reanudar y dentro del `intentar`, el `productoId` de cada posición y el id de la
  venta reanudada. La comprobación exige ticket no vacío, la misma venta reanudada (`Objects.equals` sobre `Long`),
  índice dentro de rango y el mismo producto en cada posición. `Renglon.productoId()` es `long` primitivo, así que
  `productoId() != productos.get(k)` (con `Long`) desempaqueta y compara por valor, sin el problema de comparar
  referencias de `Long`. Se aplica dos veces: antes de preguntar (`ofrecerQuitar`, que si no coincide simplemente no
  ofrece nada y deja que el cobro rechace lo que no se vende) y dentro del `intentar` de «Quitar del ticket», donde
  un cambio lanza `ValidacionException` con mensaje y no quita nada. Con el diálogo abierto la capa de abajo está
  deshabilitada, así que la segunda comprobación cubre solo la ventana entre abrirlo y confirmar. Cierra mi hallazgo 1.
- **Quitar varias**: sigue de la última posición a la primera, ahora precedido por la revalidación. Una baja que falle a
  medias (p. ej. toma perdida) deja el aviso del error y la pantalla refrescada por `intentar`.
- **`VentaSinProductosDialogo.alVolver`**: `elegir()` marca `elegido` antes de `aceptar`, de modo que `alCerrarPropio`
  (que corre en cualquier cierre, una sola vez) solo ejecuta el aviso cuando se cierra por «Volver» o Esc. Devuelve el
  propio diálogo para encadenarlo en `mostrar(...)`. El `error(...)` sobrevive al `alCerrar` de `mostrar` (que
  refresca y enfoca el escaneo pero no limpia mensajes). Cierra mi nota 3.
- **`Ticket.ventaReanudadaId()` público**: solo lectura, sin efectos; el resto del estado del ticket sigue siendo
  privado del paquete.
- **Pruebas**: `lasPosicionesNoContiguasSeQuitanDeLaUltimaALaPrimeraSinTocarLasDemas` (posiciones 0 y 2 de 3, queda
  solo el queso) cubre el orden descendente, y la captura 16c el «Volver» con su aviso y luego «Dejar en pausa».
  Cierra mi nota 2 (el camino de «Quitar del ticket» en la interfaz sigue sin prueba de vistas propia, pero la lógica
  del servicio y de la revalidación está cubierta por lectura y por la prueba de reglas).
- **Texto**: el plural usa «ya no están a la venta» / «quitarlos»; el producto borrado se trata igual que el
  desactivado en el servicio.

## Hallazgos

Ninguno.

Veredicto: APROBADO
