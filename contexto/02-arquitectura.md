# 02 · Arquitectura y reglas de código

## Stack
- Java 21 (nivel de lenguaje; JDK instalado Temurin 25) · JavaFX 21.0.5 (controls + fxml) · Maven
- SQLite (`sqlite-jdbc`) en `~/.okzo/okzo.db` (cambiar con `-Dokzo.db=ruta`) · BCrypt (`jbcrypt`). Desde la 1.0.1 la
  base vive en `~/.okzo/datos/okzo.db` (la ruta vieja queda trasladada; ver «Versión 1.0.1» en `05-modulos.md`)
- Apache POI para Excel (Módulo 3)
- Ejecutar: `mvn javafx:run` · Pruebas: `mvn test` (incluye capturas de pantalla en `target/capturas/`)
- VS Code: configuración "OKZO · Punto de venta" (clase `com.pos.app.Lanzador`)

## Estructura
```
src/main/java/com/pos/
├── app/            MainApp, Lanzador, PuestaEnMarcha (orden de arranque), Contenedor, Navegador, Vista
├── core/
│   ├── model/      Entidades inmutables (records) y enums
│   ├── dao/        Interfaz + implementación SQLite por entidad
│   ├── service/    Reglas de negocio; lanzan ValidacionException con mensajes para el usuario
│   ├── db/         ConexionBD (transacción por hilo, BEGIN IMMEDIATE/COMMIT a mano, espera 5 s) y Migraciones versionadas
│   ├── datos/      Archivos de la computadora (1.0.1): candado de instancia, traslado, decisión de arranque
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
7. **Autorización en la capa de servicio**, no solo en la interfaz:
   - Operaciones de administración llaman `Permisos.exigirJefe()` **dentro de su transacción**:
     toma al usuario de la `Sesion` (nunca de un parámetro) y lo relee de la BD (activo y jefe).
   - Operaciones delicadas en caja piden la contraseña del jefe con `AuthService.autorizarJefe(contrasena)`
     **antes** de abrir la transacción de la operación (dentro lanza `IllegalStateException`); comparte el
     bloqueo por intentos y devuelve al jefe que autorizó, cuyo id se guarda en la bitácora de la operación.
   - Eventos sensibles se registran con `BitacoraDAO.registrar(...)` **dentro de la misma transacción**.
8. **Fechas y horas en hora local de la tienda**, como texto `AAAA-MM-DD HH:MM:SS`, generadas por los
   servicios con el `Clock` inyectado (o `datetime('now','localtime')` en SQL). Así los reportes por día
   coinciden con el día de la tienda. (Las columnas `creado_en` de V1 quedaron en UTC y son informativas.)
9. **Vistas en FXML y estilo en CSS** con medidas en `em`. Nada de colores fijos fuera de `Estacion`.
   Excepción acordada: los **diálogos modales** de un módulo (`modulos/<módulo>/dialogos/`) se construyen en Java
   heredando de `modulos/comun/Dialogo`, se muestran como capa dentro de la misma ventana (heredan tema, letra y
   densidad) y solo usan clases CSS (`dialogo`, `dialogo-titulo`, …).
10. Un controlador por vista: `XxxController` ↔ `xxx.fxml`.
11. **Comentarios en español** donde aportan (el porqué, reglas de negocio) + Javadoc en clases y métodos públicos.
12. **Pruebas:** cada servicio con pruebas JUnit sobre SQLite temporal (`BaseDatosPrueba`);
    cada pantalla nueva se agrega a `VistasTest` (carga + CSS sin errores + captura).
13. Código limpio: métodos cortos, nombres claros, sin código muerto, sin duplicación innecesaria.

## Git
- Trabajo en ramas; un commit por sección revisada y aprobada.
- Mensajes en español; terminan con las líneas de atribución que indique la sesión.

## Distribución (instaladores)

- Repositorio: `github.com/jefth1/OKZO`. Cada versión se publica como Release al subir una etiqueta `vX.Y.Z`;
  GitHub Actions construye en Windows (instalador `.exe` por usuario, sin administrador, y `.zip` portable) y en
  Linux (`.deb` y `.tar.gz`). Un instalador de Windows solo se puede construir en Windows.
- `jpackage` (JDK 25) arma cada paquete con su propio Java recortado (`--add-modules` calculados con `jdeps` +
  `jdk.localedata` para es-MX); arranca por `com.pos.app.Lanzador` con JavaFX en el classpath.
- El paquete **no lleva datos**: cada equipo crea su base vacía en `~/.okzo/okzo.db` (desde la 1.0.1, `~/.okzo/datos/okzo.db`) y la configuración inicial pide
  la tienda y el jefe. Actualizar conserva los datos (las migraciones los llevan a la versión nueva).
- `--win-upgrade-uuid` es fijo (`empaquetado/empaquetar.ps1`): no cambiarlo, o un instalador nuevo no reemplazaría
  al anterior.
- Ícono provisional (`empaquetado/iconos/`, sol en el horizonte) hasta que el dueño entregue el logo real.
