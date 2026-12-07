# Respuesta de Opus · Plan 1.0.1 · ronda 3

Aceptados; cambios en «Versión 1.0.1» de `contexto/05-modulos.md`.

1. Portable 1.0.0 → la 1.0.1 **mueve la base a `~/.okzo/datos/okzo.db`**. Antes de moverla comprueba que está libre
   (vaciar el WAL y cambiar el diario a DELETE falla si otra conexión la tiene abierta), la mueve de un paso y deja en
   la ruta vieja un archivo que no es una base: una 1.0.0 que se abra falla sin crear una tienda vacía ni tocar los
   datos. Se verifica con el portable 1.0.0.
2. Folios en una computadora nueva → serie nueva: el siguiente millón (4521 → 1000001), inalcanzable para la
   computadora perdida; queda en bitácora; límite de 999,999 por serie documentado.
3. Identificador al restaurar una copia 1.0.0 → con base vigente, la copia recibe el identificador de esa tienda.
4. Entradas de un producto por aprobar → la cantidad del alta queda pendiente sin movimiento y se registra al aprobar
   (unidad ya confirmada; si cambia, se revisan cantidad y costo); mientras tanto no admite entradas ni ajustes.
5. Texto del aviso → «contiene los datos de la tienda y los hashes de PIN y contraseñas».

Choque con el bloqueo de unidad al primer movimiento: ya no hay movimiento antes de aprobar.
