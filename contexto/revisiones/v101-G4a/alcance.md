# Alcance · 1.0.1 · G4a: resurtir y diseño

Revisa el commit «G4a: resurtir y diseño» (el que sigue a `0446c87`; búscalo con `git log --oneline`). El detalle está
en `contexto/05-modulos.md`, en la nota «Hecho (G4a)» de la sección G4.

## Qué entra
- **Resurtir:** `Producto.requiereResurtir` y `marcaResurtir`; `ProductoDAOSQLite.REQUIERE_RESURTIR` y el orden de
  `stockBajo`; las marcas en `CeldasProducto`, `ExcelService` e `InicioSeccion`; la prueba
  `JefeCatalogoTest.loAgotadoSeResurteAunqueNoTengaMinimo`.
- **`ProductosSeccion`:** el selector «Mostrar» en lugar de las tres casillas.
- **`ImportarDialogo`:** el archivo junto a los botones, la ayuda que se oculta con la vista previa y el orden nuevo.
- **`InicioSeccion`:** paneles lado a lado (`.panel-lado` en `base.css`).

## Capturas
- `9h-jefe-productos-1000x640`: Productos a 1000 × 640 con letra grande;
- `12-jefe-importar-vista-previa` y `12d-jefe-importar-1000x640`: Importar;
- `11-jefe-inicio`: Inicio con ancho;
- `5b-jefe-inicio-otra-base`, `9-jefe-inicio-menu`: Inicio en otros tamaños.

## Preguntas para los revisores
- ¿Es claro el selector «Mostrar»? ¿Se pierde alguna combinación útil de las casillas?
- ¿Inicio se lee bien con las tarjetas lado a lado y una debajo de la otra?
