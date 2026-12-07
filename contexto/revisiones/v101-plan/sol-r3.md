VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `contexto/05-modulos.md:333`, `contexto/05-modulos.md:341`, `ConexionBD.java:44`, `Migraciones.java:46` — El instalador reemplaza la instalación anterior, pero una copia portable de la 1.0.0 sigue abriendo la misma ruta sin respetar el candado ni rechazar el esquema nuevo. El plan deja su retiro a una instrucción del README.  
   Por qué importa: Una copia portable que se quedó abierta o se vuelve a abrir puede escribir durante la actualización o la restauración y operar sin las restricciones nuevas.  
   Sugerencia: Definir cómo se comprueba que la base está libre antes de migrarla y cómo se deja la base operativa fuera del alcance del ejecutable anterior. Verificar ambos casos con el portable 1.0.0.

2. [ALTA] `contexto/05-modulos.md:372`, `VentaDAOSQLite.java:161`, `DevolucionService.java:55` — El salto en una computadora nueva sigue usando la misma serie numérica. Con el último folio respaldado en 4521, el primer cobro recuperado sería 6001 aunque la base perdida ya hubiera llegado a ese número.  
   Por qué importa: Una devolución se busca por folio. Un folio repetido puede llevar al cajero a una venta distinta de la que presenta el cliente.  
   Sugerencia: Exigir un límite verificable de los folios emitidos o asignar una serie distinta que forme parte del identificador mostrado y buscado en devoluciones.

3. [MEDIA] `contexto/05-modulos.md:364`, `contexto/05-modulos.md:370`, `V1__inicial.sql:8` — El plan migra la copia en el temporal y da a cada tienda un identificador en V9, pero no define cómo conserva el identificador vigente al restaurar una copia 1.0.0, que carece de él.  
   Por qué importa: Si la copia heredada recibe un identificador nuevo al migrarse, los respaldos V9 de esa misma tienda pueden quedar rechazados como si fueran de otra.  
   Sugerencia: Detectar la ausencia de identificador en la copia original y, si el jefe confirma la restauración sobre una base vigente, conservar el identificador de esa tienda en la copia que se instalará.

4. [MEDIA] `contexto/05-modulos.md:425`, `contexto/05-modulos.md:429`, `ProductoService.java:133`, `InventarioService.java:89` — Un producto «Por aprobar» puede recibir mercancía antes de que el jefe revise su unidad. El primer movimiento impide corregirla por la ruta vigente.  
   Por qué importa: Si el cajero propone piezas para un producto que se vende por kilo y registra la entrada, el jefe llega a la aprobación con la unidad equivocada bloqueada y la existencia ligada a ese registro.  
   Sugerencia: Permitir capturar la entrada como pendiente y aplicarla después de que el jefe confirme la unidad. Si la unidad cambia, pedir que se revise la cantidad y el costo antes de registrar el movimiento.

5. [BAJA] `contexto/05-modulos.md:352`, `V1__inicial.sql:14`, `Secretos.java:52` — El aviso para destinos sin permisos privados dice que las contraseñas van cifradas. La base guarda hashes BCrypt de PIN y contraseñas, y el plan deja fuera el cifrado del respaldo.  
   Por qué importa: La confirmación puede dar al jefe una impresión equivocada de la protección de la copia.  
   Sugerencia: Mostrar «El respaldo contiene datos de la tienda y hashes de PIN y contraseñas. Cualquiera con acceso a esta memoria puede copiar el archivo».

## Choques con el resto del proyecto

- La recepción de mercancía antes de aprobar la unidad choca con el bloqueo al primer movimiento de `contexto/05-modulos.md:129`.

## Lo que está bien

- El servicio bloquea la venta de altas sin aprobar y exige permisos separados para la existencia inicial, el costo de catálogo y el cambio de unidad de productos existentes. Se conserva la confirmación de valores. `contexto/05-modulos.md:420`, `contexto/05-modulos.md:425`
- Cuando ambas bases están disponibles, el cálculo conserva los mínimos de folio registrados. La recuperación de una base dañada queda accesible antes de la inicialización normal y conserva el archivo dañado al instalar la copia. `contexto/05-modulos.md:345`, `contexto/05-modulos.md:372`
- El temporal se crea privado antes de escribir cuando el destino lo permite. El plan ofrece la carpeta privada si el destino elegido no admite publicar sin sobrescribir. `contexto/05-modulos.md:349`, `contexto/05-modulos.md:354`