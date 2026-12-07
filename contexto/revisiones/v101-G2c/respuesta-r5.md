# Respuesta a la ronda 4 de Sol · G2c (verificación)

Astra (r3) y Sonnet (r5) ya aprobaron. La corrección está en el último commit de la rama («G2c/G2d/G2e: correcciones
de la revisión r4»).

## Sol 1 · [MEDIA] La instrucción de piezas aplicada a granel duplicaba peso

Corregido. `CambioPrecio` ahora indica si el producto es a granel (`unidad == KG`), y el aviso da la instrucción que
corresponde a cómo se agrega cada uno:
- **Por pieza** (el escaneo suma al renglón que ya tiene el precio nuevo): «agrégalo otra vez, deja con F3 en el
  renglón del precio nuevo todas las piezas (también las del renglón anterior) y después quita el renglón anterior».
- **A granel** (cada escaneo pide el peso y abre su propio renglón): «agrégalo otra vez con el peso del renglón
  anterior y después quita ese renglón». Los renglones que ya tienen el precio vigente no se tocan.
- Si hay de los dos, el aviso dice «por pieza: …; a granel: …».

En tu ejemplo de granel (0.350 kg al precio anterior y 0.200 kg al vigente), escanear y capturar 0.350 kg abre un
renglón nuevo. Al quitar el anterior quedan 0.550 kg al precio vigente.

La prueba nueva `AvisoPreciosTest` cubre los tres casos: por pieza, a granel y mezclado.
