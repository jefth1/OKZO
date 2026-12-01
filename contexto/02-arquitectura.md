# 02 · Arquitectura y reglas de código

## Stack
- Java 21 (nivel de lenguaje; JDK instalado Temurin 25) · JavaFX 21.0.5 (controls + fxml) · Maven
- SQLite (`sqlite-jdbc`) en `~/.okzo/okzo.db` (cambiar con `-Dokzo.db=ruta`) · BCrypt (`jbcrypt`)
- Apache POI para Excel (Módulo 3)
- Ejecutar: `mvn javafx:run` · Pruebas: `mvn test` (incluye capturas de pantalla en `target/capturas/`)
- VS Code: configuración "OKZO · Punto de venta" (clase `com.pos.app.Lanzador`)

## Estructura
```
src/main/java/com/pos/
├── app/            MainApp, Lanzador, Contenedor (arma DAO + servicios), Navegador, Vista
├── core/
│   ├── model/      Entidades inmutables (records) y enums
│   ├── dao/        Interfaz + implementación SQLite por entidad
│   ├── service/    Reglas de negocio; lanzan ValidacionException con mensajes para el usuario
│   ├── db/         ConexionBD (transacción por hilo) y Migraciones versionadas
│   ├── session/    Sesion: usuario actual y su apariencia
│   ├── tema/       Estacion (paletas), Apariencia, GestorTema, EscenaOcaso
│   └── util/       Fechas, Controles, Dinero…
└── modulos/        Un controlador JavaFX por vista
    ├── login/  comun/  trabajador/  administrador/

src/main/resources/
├── com/pos/vistas/          FXML por módulo
├── com/pos/css/base.css     Estilos con variables -okzo-*
└── db/migraciones/          V1__inicial.sql, V2__…
```

## Reglas
1. **Capas:** Controlador → Service → DAO → ConexionBD. Nunca al revés. Los controladores **no** hacen SQL.
   Los servicios se obtienen de `Contenedor`.
2. **Conexiones:** los DAO usan `bd.usar(...)`; operaciones de varios pasos van en `bd.enTransaccion(...)`.
3. **Esquema:** cada cambio es una migración nueva al final de `Migraciones.SCRIPTS`. Nunca editar una ya publicada.
4. **SQL siempre parametrizado** (`PreparedStatement` con `?`). Prohibido concatenar datos del usuario.
5. **Dinero en centavos (`long`)** en modelo y base de datos; **cantidades a granel en milésimas** (gramos).
   Nunca `double`/`float` para dinero. Formato con `Dinero.formato(...)` (`$1,234.50`).
6. **Errores de negocio:** `ValidacionException` con mensaje en español listo para mostrar.
   Errores técnicos: `DatosException` (no se muestran tal cual al usuario final).
7. **Autorización en la capa de servicio**, no solo en la interfaz: una operación de jefe valida el rol
   o una autorización con contraseña del jefe aunque la pantalla ya lo haya pedido.
8. **Vistas en FXML y estilo en CSS** con medidas en `em`. Nada de colores fijos fuera de `Estacion`.
9. Un controlador por vista: `XxxController` ↔ `xxx.fxml`.
10. **Comentarios en español** donde aportan (el porqué, reglas de negocio) + Javadoc en clases y métodos públicos.
11. **Pruebas:** cada servicio con pruebas JUnit sobre SQLite temporal (`BaseDatosPrueba`);
    cada pantalla nueva se agrega a `VistasTest` (carga + CSS sin errores + captura).
12. Código limpio: métodos cortos, nombres claros, sin código muerto, sin duplicación innecesaria.

## Git
- Trabajo en ramas; un commit por sección revisada y aprobada.
- Mensajes en español; terminan con las líneas de atribución que indique la sesión.
