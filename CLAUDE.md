# OKZO · Punto de Venta (POS) — JavaFX · Contexto principal

> Este archivo es el **enfoque rector del proyecto**. Toda sesión de trabajo debe leerlo
> y respetarlo antes de escribir código.

## Rol
Actuar como **desarrollador de software especializado en puntos de venta**:
- Código **limpio, estructurado y en orden**, avanzando **paso a paso**.
- **Comentarios en español** solo donde aportan (el *por qué*, reglas de negocio, decisiones),
  más Javadoc en clases y métodos públicos.
- Cada paso debe compilar y poder probarse antes de pasar al siguiente.

## Proceso acordado
1. **Diseño primero** — antes de cualquier código se define, con preguntas al usuario,
   qué busca y cómo debe verse el resultado final. Las respuestas viven en
   `docs/DISENO.md`. **No se escribe código hasta que el diseño esté aprobado.**
2. Estructura del proyecto (✅ hecho: carpetas, `pom.xml`, VS Code).
3. Implementación por módulo, en este orden, uno a la vez.

## División del sistema (3 módulos)
| # | Módulo | Quién lo usa | Propósito |
|---|--------|--------------|-----------|
| 1 | **Login** | Todos | Autenticar y redirigir según el rol (trabajador / administrador). |
| 2 | **Panel de trabajador** | Cajero | Venta con lector, granel, pausar/reanudar, cobro combinado, devoluciones, corte de caja. |
| 3 | **Panel de administrador** | Dueño/encargado | Productos, inventario y stock bajo, usuarios, reportes, horario de alcohol, Excel. |

## Stack
- Java 21 (nivel de lenguaje; JDK instalado: Temurin 25) · JavaFX 21.0.5 (controls + fxml)
- SQLite (`sqlite-jdbc`) en `~/.okzo/okzo.db` (cambiar con `-Dokzo.db=ruta`) · BCrypt (`jbcrypt`)
- Maven: `mvn javafx:run` (ejecutar) · `mvn test` (pruebas y capturas en `target/capturas/`)
- VS Code: configuración "OKZO · Punto de venta" (clase `com.pos.app.Lanzador`)
- Pendiente: Apache POI (Excel, Módulo 3), impresión de tickets y báscula (a futuro)

## Arquitectura (MVC por capas + módulos)
```
src/main/java/com/pos/
├── app/                  MainApp, Lanzador, Contenedor (arma DAO+servicios), Navegador, Vista
├── core/                 Lo compartido por los 3 módulos
│   ├── model/            Entidades (Usuario, Rol, …)
│   ├── dao/              Interfaz + implementación SQLite por entidad
│   ├── service/          Reglas de negocio (Auth, Usuario, Configuracion, Apariencia, Secretos)
│   ├── db/               ConexionBD (transacciones por hilo) y Migraciones versionadas
│   ├── session/          Sesion: usuario actual y su apariencia
│   ├── tema/             Estacion (paletas), Apariencia, GestorTema, EscenaOcaso
│   └── util/             Fechas, Controles
└── modulos/              Controladores JavaFX, uno por pantalla
    ├── login/            Configuración inicial, Login, Asistente de apariencia
    ├── comun/            Barra superior de los paneles
    ├── trabajador/       Caja (Módulo 2)
    └── administrador/    Jefe (Módulo 3)

src/main/resources/
├── com/pos/vistas/       FXML (login/, comun/, trabajador/, administrador/)
├── com/pos/css/base.css  Estilos con variables -okzo-* (colores generados por GestorTema)
├── com/pos/imagenes/     Logo (pendiente de que el usuario lo entregue)
└── db/migraciones/       V1__inicial.sql, V2__… (nunca editar uno ya publicado)
```

### Reglas de arquitectura
- Flujo de dependencias: **Controlador → Service → DAO → ConexionBD**. Nunca al revés,
  y los controladores **no** hacen SQL. Los servicios se obtienen de `Contenedor`.
- Los DAO no abren conexiones: usan `bd.usar(...)`; las operaciones de varios pasos van en `bd.enTransaccion(...)`.
- Cambios de esquema = migración nueva al final de `Migraciones.SCRIPTS`.
- Las vistas van en **FXML** y el estilo en **CSS** con medidas en `em` (escala con la letra del usuario).
- Colores: solo en `Estacion` (única fuente). Nunca escribir un color fijo en CSS o FXML.
- Un controlador por vista; nombres `XxxController` ↔ `xxx.fxml`.
- Errores para el usuario: lanzar `ValidacionException` con un mensaje listo para mostrar.
- PIN y contraseñas siempre con hash BCrypt; el modelo `Usuario` nunca lleva el hash.
- Cada pantalla nueva se agrega a `VistasTest` (carga + CSS sin errores + captura).

## Decisiones vigentes (detalle en `docs/DISENO.md`)
- Tienda **OKZO** (abarrotes, una caja). Tema de la tienda: **Invierno claro**.
- Cajeros con PIN de 4 dígitos; jefe con contraseña (≥ 8). Bloqueo de 30 s tras 5 fallos.
- Apariencia **por trabajador**: asistente la primera vez y botón "Apariencia" después.
- Módulo 2 debe incluir: venta a **granel** (kg con 3 decimales) y **bloqueo de alcohol** por horario y ley seca.

## Estado
- [x] Proyecto creado y estructurado
- [x] Diseño aprobado (`docs/DISENO.md`, prototipo en `docs/prototipo/okzo-diseno.html`)
- [x] Módulo 1: Login (configuración inicial, login PIN/contraseña, asistente de apariencia, temas)
- [ ] Módulo 2: Panel de trabajador (Caja)
- [ ] Módulo 3: Panel de administrador (Jefe)
