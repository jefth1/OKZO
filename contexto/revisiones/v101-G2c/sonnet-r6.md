# Sonnet · G2c · ronda 6 (verificación del commit e9ab03b)

Alcance: `CambioPrecio.granel`, `CajaController.textoPreciosCambiados`, `AvisoPreciosTest`.

## Verificado
- `VentaService.revisarCatalogo` llena `granel` con `r.unidad() == Unidad.KG`. `Unidad` solo tiene PIEZA y KG, así que
  el booleano cubre todos los casos. La prueba de `CajaReglasTest` se actualizó al nuevo constructor.
- `textoPreciosCambiados` arma tres variantes correctas:
  - solo piezas: «Para cobrar el nuevo: agrégalo otra vez, deja con F3 ... todas las piezas ...»;
  - solo granel: «Para cobrar el nuevo: agrégalo otra vez con el peso del renglón anterior y después quita ese renglón.»;
  - mezcla: «Para cobrar el nuevo, por pieza: ...; a granel: ...».
  La puntuación es correcta en las tres y el texto termina en un solo punto.
- La instrucción a granel es coherente con `Ticket.agregar`, que solo combina renglones PIEZA: cada escaneo a granel
  abre su renglón, así que capturar solo el peso anterior no duplica lo ya agregado al precio vigente.
- `AvisoPreciosTest` cubre las tres variantes con aserciones sobre el texto; el método pasó a visibilidad de paquete
  sin cambiar su comportamiento.

## Hallazgos
1. [INFO] `CajaController.java` (`textoPreciosCambiados`): en una mezcla el aviso no dice qué nombre es por pieza y
   cuál a granel; el cajero lo deduce por «/ kg» en pantalla. Opcional.

Sin hallazgos bloqueantes. El de la ronda anterior (instrucción de piezas aplicada a granel) quedó corregido.

Veredicto: APROBADO
