VEREDICTO: APROBADO

## Hallazgos

Ninguno.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

La confirmación resuelve el hallazgo de la ronda 1. El título destaca el cambio de $970.50 y el cuerpo muestra juntos el total de $29.50 y el efectivo recibido de $1,000.00. «Corregir Enter» es la única acción primaria y «Dar el cambio» queda como elección explícita (`15a-cobro-cambio-grande.png`).

Al corregir, `1000.00` queda visible en el campo de monto. La ayuda explica que el pago se quitó y cómo reemplazarlo. «Sin pagos todavía», «Falta $29.50» y «Cambio $0.00» reflejan el mismo estado (`15b-cobro-tras-corregir.png`). Tras cobrar, la caja muestra «Folio 5 · Cambio $570.50» junto al ticket vacío (`15c-cobro-corregido-y-cobrado.png`).

El corte retira las cifras anteriores y la diferencia antes de recargar. Si la lectura falla, el mensaje indica qué botón permite reintentar (`CorteDialogo.java:51`).

La comprobación visual se limitó a las tres capturas adjuntas en Invierno claro a 1280 × 800.