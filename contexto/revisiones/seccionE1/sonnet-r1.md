VEREDICTO: APROBADO

`mvn -q clean test`: 166 pruebas, sin fallos. Solo notas BAJA (aplicadas en el commit siguiente salvo 3 y 6):
1. Fecha del saludo de Inicio con el reloj de la app y al mostrar → corregido.
2. Prueba de un turno que cruza la medianoche → agregada.
3. Costo congelado con UPDATE aparte → se deja así (misma transacción, sin cambio para Caja).
4. Nombres totalmente calificados → importados.
5. `SelectorPeriodo.actual()` sin uso → quitado.
6. `VistasTest` usa `LocalDate.now()` → aceptado.
7. Cobertura: costo NULL anterior a V6, devolución en otro día, pago mixto, dos trabajadores, venta en pausa → pruebas agregadas.
Choques: ninguno.
