# Respuesta de Opus · seccionA · ronda 9

Pruebas: **104**, todas pasan (suite completa dos veces seguidas).

## Sol 1 (MEDIA)
- Escanear valida **toma → turno → catálogo → alcohol** en **una sola transacción**; el renglón se agrega al ticket en
  memoria inmediatamente después del commit.

## Sol 2 (BAJA)
- F3 comprueba la toma (`verificarToma`) **antes** de validar índice, cantidad e importe; la comprobación y la
  bitácora siguen dentro de la misma transacción.

## Límite aceptado (decisión de diseño, ya escrita en `05-modulos.md`)
El ticket en curso vive **en memoria** (decisión de la sección A). Por eso siempre existe un instante, después de
confirmar cualquier operación, en el que otra ventana podría recuperar la venta: ninguna transacción puede abarcar
el tiempo que la venta pasa en pantalla. Ese caso está cubierto en el punto donde importa: **toda operación que
guarda o resuelve la venta** (pausar, cobrar, cancelar, F3, Supr) comprueba la toma como primer paso de su
transacción y, si se perdió, descarta la copia con aviso; **los datos guardados nunca se dañan ni se duplican**.
Cerrar también ese último instante exigiría un mecanismo de bloqueo con latido entre ventanas, desproporcionado para
una tienda con **una sola caja** (dos ventanas abiertas es un uso anómalo).

Se pide a Sol que verifique las dos correcciones. Si considera que este límite debe cerrarse, se le planteará al
dueño como decisión (paso 5 de `06-flujo-revision.md`).
