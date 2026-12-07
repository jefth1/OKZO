# Respuesta a la ronda 3 · G2c (verificación)

Astra aprobó la ronda 3. La corrección para Sol está en el último commit de la rama («G2c/G2d/G2e: correcciones de
la revisión r3»), en `CajaController.textoPreciosCambiados`.

## Sol 1 · [MEDIA] «Con la misma cantidad (F3)» podía reducir piezas

Corregido. El texto ahora dice: «El ticket conserva el precio con que se agregó. Para cobrar el nuevo: agrégalo otra
vez, deja con F3 en el renglón del precio nuevo **todas las piezas (también las del renglón anterior)** y después
quita el renglón anterior.».

En tu ejemplo, con tres leches a $29.50 y dos a $31.00, escanear suma la sexta al renglón de $31.00. F3 lo deja en
5, que son todas las piezas, y al quitar el renglón de $29.50 quedan cinco a $31.00. Si no había renglón al precio
nuevo, escanear lo crea, F3 lo deja con las piezas del renglón anterior y el resultado es el mismo.
