# Alcance · 1.0.1 · G2d (búsqueda F2 rápida)

Revisa **solo** esta subsección. El plan aprobado está en `contexto/05-modulos.md`, «Versión 1.0.1», punto G2.6;
lo implementado está en su nota «*Hecho (G2d)*».

Los cambios son el commit de G2d, que ya está en el historial: búscalo con `git log --oneline -4` (el que empieza
con «1.0.1 · G2d») y revisa con `git show <hash>`. Lo que vaya después es G2e, en curso, y no es de esta revisión.

- `src/main/resources/db/migraciones/V10__busqueda_y_alcohol.sql`: agrega `productos.nombre_busqueda` y
  `regla_alcohol.confirmada`. Esta segunda columna todavía no se usa: es de G2e, que se revisa aparte.
- `core/db/Migraciones.java`: V10 y `rellenarNombresDeBusqueda`, que corre en cada arranque dentro de la
  transacción de migraciones.
- `core/dao/ProductoDAOSQLite.java`:
  - `buscarPorTexto` filtra en SQL, con `escaparLike` y las filas sin `nombre_busqueda` comparadas en Java;
  - `insertar` y `actualizar` escriben `nombre_busqueda`.
- `modulos/trabajador/dialogos/BusquedaDialogo.java`: espera de 150 ms tras la última tecla y `asegurarVigente`.
- **Pruebas:**
  - nueva `core/dao/BusquedaProductosTest`: acentos, código, comodines literales, edición, inactivos, filas por
    fuera y rendimiento con 20,000 productos;
  - `MigracionesTest.unaTiendaQueActualizaDeV9…`;
  - `VistasTest.laBusquedaF2EsperaLaUltimaTeclaYEnterUsaElTextoActual`, con la captura `16d-busqueda-f2`.
- La suite completa pasa: 356 pruebas, 1 omitida.
