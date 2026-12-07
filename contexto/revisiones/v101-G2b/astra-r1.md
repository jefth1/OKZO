VEREDICTO: APROBADO

## Hallazgos

1. [BAJA] `CobroDialogo.java:232` — La confirmación pide revisar el monto recibido, pero repite el cambio de $970.50 y deja los $1,000.00 recibidos en la capa atenuada (`15a-cobro-cambio-grande`).
   Por qué importa: El cajero tiene que buscar en el fondo la cifra que debe comparar con el efectivo que tiene en la mano.
   Sugerencia: Conservar «¿Dar $970.50 de cambio?» como título y mostrar en el cuerpo «Total: $29.50. Efectivo recibido: $1,000.00». En pagos combinados, usar el importe correspondiente al efectivo.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

En `15a-cobro-cambio-grande`, «Corregir  Enter» es la única acción primaria y «Dar el cambio» queda como elección explícita. Al volver al cobro, el pago, el cambio y «Quitar último pago» siguen visibles (`15b-cobro-tras-corregir`).

El cobro conserva el estado vacío «Sin pagos todavía» y elimina el aviso de impresión (`7b-caja-cobro`). Si cambian las cifras del corte, el diálogo recarga el resumen antes de mostrar el motivo (`CorteDialogo.java:114`). La comprobación visual se limitó a las tres capturas en Invierno claro a 1280 × 800.