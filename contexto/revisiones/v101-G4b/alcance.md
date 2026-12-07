# Alcance · 1.0.1 · G4b: limpieza

Revisa el commit `8fc6c15` («G4b: limpieza»), con `git show 8fc6c15`. El detalle está en `contexto/05-modulos.md`, en la nota «Hecho (G4b)» de la
sección G4.

## Qué entra
- `Seccion` sin `llegaEn` ni `disponible`; se borró `ProximamenteSeccion`; `PanelAdministradorController` e
  `InicioSeccion`.
- `CajaController` sin el import duplicado y comentario en `panel-trabajador.fxml`.
- `Contenedor.usarRelojDePrueba` y `reloj()`; `LoginController` e `ImportarDialogo` usan ese reloj; `VistasTest` con
  fecha fija.
- `mvnw`, `mvnw.cmd` y `.mvn/wrapper/maven-wrapper.properties`.
- `docs/DISENO.md`.
- Las notas de G4a (`contexto/revisiones/v101-G4a/respuesta-r1.md`): `ProductosSeccion`, `InventarioSeccion`,
  `InventarioService` (Javadoc) e `ImportarDialogo`.

## Preguntas para los revisores
- ¿El reloj de prueba puede filtrarse a la app real o a otras clases de prueba?
- ¿`docs/DISENO.md` describe bien la 1.0.1?
