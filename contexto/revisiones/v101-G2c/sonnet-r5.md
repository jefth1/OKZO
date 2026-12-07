# G2c · Revisión de código · Sonnet · ronda 5 (verificación)

Alcance: `respuesta-r4.md`, commit `7b19657` (texto de `textoPreciosCambiados`). Solo lectura.

## Verificación

- **Texto nuevo**: «Para cobrar el nuevo: agrégalo otra vez, deja con F3 en el renglón del precio nuevo todas las
  piezas (también las del renglón anterior) y después quita el renglón anterior.» Es correcto con la mecánica real:
  `Ticket.agregar` combina piezas con el mismo producto, precio y unidad, así que escanear suma al renglón del precio
  nuevo si ya existe (o lo crea con una pieza); tras escanear, el renglón queda elegido y F3 fija su cantidad absoluta.
  Con 3 a $29.50 y 2 a $31.00, escanear da 3 a $31.00, F3 a 5 y al quitar el renglón viejo quedan 5 a $31.00; sin
  renglón nuevo previo, escanear crea 1 y F3 lo deja en 3. En ambos casos el total de piezas se conserva, que es lo que
  faltaba (la versión anterior podía reducirlas).
- La prueba de vistas cambió su aserción al texto nuevo («deja con F3 en el renglón del precio nuevo todas las piezas
  (también las del renglón anterior) y después quita el renglón anterior»). El resto de G2c no se tocó.

## Hallazgos

1. **[INFO]** El texto habla de «piezas»; con un producto a granel (cada escaneo crea un renglón nuevo, nunca se
   combina) la instrucción sería «el mismo peso». Es un caso poco común y el aviso se entiende igual.

Ninguno bloquea.

Veredicto: APROBADO
