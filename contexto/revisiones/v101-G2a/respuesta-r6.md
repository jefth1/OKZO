# Respuesta a la ronda 6 · G2a (verificación)

Los cambios siguen sin commit: `git diff 86e5a75`. La suite completa pasa: 339 pruebas, 1 omitida.

## Sol

1. **[MEDIA] Si fallaba el refresco tras agregar una pieza, el código seguía en el campo y se podía cobrar de más.**
   Corregido de raíz: `CajaController.refrescar()` ya no lanza.
   - Lo único que lee la base es el conteo de ventas en pausa para el botón «Reanudar». Ahora atrapa también los
     `RuntimeException`, los registra en la consola y deja el botón sin número. La tabla, el total y las piezas se
     pintan desde el ticket en memoria.
   - Así `agregarDirecto` llega a la selección y `trasAgregar` vacía el código en cuanto el producto quedó en el
     ticket. Ya no se muestra «No se pudo completar», que habría llevado a escanear otra vez. Vale igual para el
     granel: el código se vacía al aplicar el peso.
   - Los `try` alrededor de `refrescar()` de las rondas 4 y 5 quedan como defensa y no estorban.

## Sonnet (aprobado en la ronda 6) y Astra (aprobado en la ronda 4)

Nota 1 de Sonnet: el `refrescar()` extra en `quitar()` es redundante, pero no causa daño y ahora no puede lanzar. Se
deja.
