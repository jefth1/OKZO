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
| 2 | **Panel de trabajador** | Cajero | Operación diaria de venta (alcance exacto: pendiente de diseño). |
| 3 | **Panel de administrador** | Dueño/encargado | Gestión y control del negocio (alcance exacto: pendiente de diseño). |

## Stack
- Java 21 (nivel de lenguaje; JDK instalado: Temurin 25) · JavaFX 21.0.5 (controls + fxml)
- Maven (`mvn javafx:run`) · VS Code con Extension Pack for Java
- Base de datos, hash de contraseñas, impresión de tickets: **pendientes de diseño**
- Clase de arranque prevista: `com.pos.app.MainApp`

## Arquitectura (MVC por capas + módulos)
```
src/main/java/com/pos/
├── app/                  Arranque de la aplicación y navegación entre pantallas
├── core/                 Lo compartido por los 3 módulos
│   ├── model/            Entidades (Usuario, Producto, Venta, ...)
│   ├── dao/              Acceso a datos (una clase DAO por entidad)
│   ├── service/          Lógica de negocio (validaciones, cálculos, reglas)
│   ├── db/               Conexión a la base de datos
│   ├── session/          Usuario autenticado y su rol
│   └── util/             Utilidades (formato de moneda, alertas, etc.)
└── modulos/              Controladores JavaFX, uno por pantalla
    ├── login/
    ├── trabajador/
    └── administrador/

src/main/resources/
├── com/pos/vistas/       Archivos FXML (login/, trabajador/, administrador/, comun/)
├── com/pos/css/          Hojas de estilo
├── com/pos/imagenes/     Logo, iconos
└── db/                   Script de esquema y datos iniciales
```

### Reglas de arquitectura
- Flujo de dependencias: **Controlador → Service → DAO → DB**. Nunca al revés,
  y los controladores **no** hacen SQL.
- Las vistas van en **FXML** y el estilo en **CSS**, no en el código Java.
- Un controlador por vista; nombres `XxxController` ↔ `xxx.fxml`.
- El rol se valida en el login **y** al abrir cada panel (un trabajador nunca accede al admin).
- Contraseñas siempre con hash, nunca en texto plano.

## Estado
- [x] Proyecto creado y estructurado (sin código)
- [~] Diseño propuesto, esperando aprobación (`docs/DISENO.md`, prototipo en `docs/prototipo/okzo-diseno.html`)
- [ ] Módulo 1: Login
- [ ] Módulo 2: Panel de trabajador
- [ ] Módulo 3: Panel de administrador
