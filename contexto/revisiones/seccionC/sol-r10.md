VEREDICTO: APROBADO

## Hallazgos

1. [BAJA] `ProductoDialogo.java:295`, `ProductoDialogo.java:302`, `ProductoDialogo.java:320` — Cuando un conflicto deja un precio pendiente de confirmar por unidad, el aviso dice «se guardará por kilo» y termina con «Después guarda otra vez». Si el jefe conserva la cifra, la siguiente pulsación de Guardar muestra la confirmación y deja el formulario abierto.  
   Por qué importa: El jefe puede esperar que esa pulsación aplique el cambio y encontrarse con un paso adicional. El caso de $16.00 por kilo está cubierto en `VistasTest.java:674` y `VistasTest.java:684`.  
   Sugerencia: Mientras haya valores pendientes, cerrar el aviso con «Pulsa Guardar para revisar la confirmación por kilo», usando la unidad elegida. Mantener «Después guarda otra vez» cuando solo quede revisar el conflicto.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

- El aviso usa el singular cuando queda un solo valor pendiente y coloca la instrucción de guardado al final. Al volver a Pieza desaparecen la advertencia de unidad y la marca del precio, y se conserva «Revisa el nombre y el precio». `ProductoDialogo.java:285`, `ProductoDialogo.java:365`, `VistasTest.java:765`.
- La edición relee al jefe activo y compara la versión vigente antes de escribir. El conteo físico detecta movimientos aunque el saldo coincida y registra el ajuste y su bitácora dentro de la misma transacción. `ProductoService.java:124`, `Permisos.java:53`, `InventarioService.java:122`, `InventarioService.java:140`, `InventarioService.java:157`.

Revisión estática del código y las pruebas fuente, con las capturas adjuntas como referencia. Maven quedó sin ejecutar.