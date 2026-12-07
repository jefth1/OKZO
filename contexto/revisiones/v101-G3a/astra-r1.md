VEREDICTO: APROBADO

## Hallazgos

1. [BAJA] `17a-permisos-cajero.png` y `Permiso.java:22` — La captura incluye «proveedor» entre los datos que el cajero puede editar. El texto del commit `15c8418` enumera «nombre, código, categoría y mínimo».
   Por qué importa: La captura atribuye al permiso un alcance distinto del documentado para esta ronda en `contexto/05-modulos.md:591`.
   Sugerencia: Regenerar la captura desde `15c8418` para que la evidencia visual corresponda a la versión revisada.

2. [BAJA] `PermisosDialogo.java:39` — La introducción dice «Vender, cobrar y hacer su corte siempre puede». El orden de las palabras dificulta la lectura de una instrucción breve.
   Por qué importa: Esa frase explica qué podrá seguir haciendo el cajero aunque el jefe quite todas las casillas.
   Sugerencia: Usar «Siempre puede vender, cobrar y hacer su corte. Si le quitas un permiso, el cambio se aplica desde su siguiente acción».

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

En `17a-permisos-cajero.png` se distingue qué puede delegar el jefe y qué conserva bajo su control. «Merma, conteo y correcciones» da ejemplos concretos, y cada permiso que requiere ver el inventario lo indica junto a su casilla. «Guardar permisos» es la única acción primaria del diálogo.

En `17b-usuarios-permisos-guardados.png`, el aviso identifica a Ana López y enumera los cuatro permisos que resume su fila con «4 de 6». Ambas capturas muestran Invierno claro a 1280 × 800. El cuerpo desplazable está previsto en `Dialogo.java:94`, pero las capturas no permiten confirmar el resultado visual a 1000 × 640, con letra grande o en modo oscuro.