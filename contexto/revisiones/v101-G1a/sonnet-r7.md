VEREDICTO: APROBADO

Corrió `mvn -q test -Dtest=ArranqueTest`: pasa. `esCarpetaPropia` lee atributos sin seguir enlaces, rechaza no
directorios, «otros» y enlaces, y compara rutas reales (ambos lados con `toRealPath`, sin falsos rechazos si
`~/.okzo` está bajo un enlace). Un enlace roto falla en el primer filtro. La prueba de unión NTFS (solo Windows) está
bien planteada. Sin hallazgos.

Choques: ninguno.
