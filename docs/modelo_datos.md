# Modelo de datos: SuperAndes (F0-01)

Este documento define el esquema relacional de **SuperAndes** (PostgreSQL) y su mapeo al monolito modular en Spring Boot (`co.superandes`). Sirve como referencia para la migración Flyway `V1` (`F0-05`) y las entidades JPA de cada módulo.

---

## 1. Convenciones y reglas de arquitectura

- **Nomenclatura:** tablas y columnas en `snake_case` en español; clases, enums y atributos Java en inglés dentro de `co.superandes.<modulo>.domain`.
- **Dinero:** `NUMERIC(12, 2)` en PostgreSQL ↔ `BigDecimal` en Java (nunca `double` ni `float`).
- **Fechas:** `TIMESTAMPTZ` ↔ `Instant` para marcas de tiempo; `DATE` ↔ `LocalDate` para fechas de calendario (`fecha_prometida`, `fecha_entrega`).
- **Integridad:** `spring.jpa.hibernate.ddl-auto=validate`; el esquema solo cambia mediante migraciones Flyway (`V{n}__descripcion.sql`).
- **Desacoplamiento modular:** en PostgreSQL todas las relaciones entre módulos tienen `FOREIGN KEY` reales; en JPA, las referencias hacia otro módulo se mapean como atributos escalares (`Long`) y nunca importando `@Entity` de otro módulo.
- **Módulo `dashboard`:** no posee tablas ni entidades propias; consulta en modo solo lectura sobre `venta`, `detalle_venta`, `producto`, `inventario`, `pedido_compra`, `sucursal` y `cliente`.

---

## 2. Diagrama Entidad–Relación

```mermaid
erDiagram
    usuario {
        bigserial id PK
        varchar email UK
        varchar password_hash
    }
    roles {
        bigserial id PK
        varchar nombre UK
    }
    usuario_roles {
        bigint usuario_id PK, FK
        bigint rol_id PK, FK
    }
    sucursal {
        bigserial id PK
        varchar nombre UK
        varchar ciudad
    }
    proveedor {
        bigserial id PK
        varchar nombre
        varchar contacto
        boolean activo
    }
    producto {
        bigserial id PK
        varchar nombre
        varchar categoria
        numeric costo
        numeric precio
        integer stock_minimo
        bigint proveedor_id FK
        boolean activo
    }
    inventario {
        bigserial id PK
        bigint producto_id FK
        bigint sucursal_id FK
        integer cantidad
    }
    ajuste_inventario {
        bigserial id PK
        bigint producto_id FK
        bigint sucursal_id FK
        integer delta
        varchar motivo
        bigint usuario_id FK
        timestamptz fecha
    }
    pedido_compra {
        bigserial id PK
        bigint proveedor_id FK
        bigint sucursal_id FK
        bigint usuario_id FK
        varchar estado
        timestamptz fecha_creacion
        date fecha_prometida
        date fecha_entrega
    }
    detalle_pedido {
        bigserial id PK
        bigint pedido_id FK
        bigint producto_id FK
        integer cantidad
    }
    cliente {
        bigserial id PK
        varchar nombre
        varchar documento UK
        varchar email
        timestamptz fecha_registro
    }
    venta {
        bigserial id PK
        bigint sucursal_id FK
        bigint cliente_id FK
        bigint usuario_id FK
        timestamptz fecha
        numeric total
    }
    detalle_venta {
        bigserial id PK
        bigint venta_id FK
        bigint producto_id FK
        integer cantidad
        numeric precio_unitario
        numeric costo_unitario
    }
    agent_log {
        bigserial id PK
        varchar agente
        varchar accion
        text entrada
        text salida
        timestamptz fecha
    }
    chat_log {
        bigserial id PK
        bigint usuario_id FK
        text pregunta
        text respuesta
        text herramientas_usadas
        timestamptz fecha
    }

    usuario ||--o{ usuario_roles : "tiene"
    roles ||--o{ usuario_roles : "asignado_a"
    proveedor ||--o{ producto : "suministra"
    producto ||--o{ inventario : "se_almacena_en"
    sucursal ||--o{ inventario : "mantiene"
    producto ||--o{ ajuste_inventario : "ajusta"
    sucursal ||--o{ ajuste_inventario : "registra"
    usuario ||--o{ ajuste_inventario : "ejecuta"
    proveedor ||--o{ pedido_compra : "recibe"
    sucursal ||--o{ pedido_compra : "solicita"
    usuario ||--o{ pedido_compra : "crea"
    pedido_compra ||--|{ detalle_pedido : "contiene"
    producto ||--o{ detalle_pedido : "solicitado_en"
    sucursal ||--o{ venta : "realiza"
    cliente o|--o{ venta : "compra"
    usuario ||--o{ venta : "atiende"
    venta ||--|{ detalle_venta : "incluye"
    producto ||--o{ detalle_venta : "vendido_en"
    usuario ||--o{ chat_log : "consulta"
```

---

## 3. Diccionario de tablas por módulo

### 3.1 Módulo `shared` (`co.superandes.shared.domain`)

#### `roles` (`Role`)
Catálogo fijo de roles del MVP para Spring Security.

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador del rol |
| `nombre` | `VARCHAR(30)` | `NOT NULL UNIQUE`, `CHECK (nombre IN ('ADMIN', 'GERENTE'))` | Nombre del rol del MVP |

#### `usuario` (`User`)

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador del usuario |
| `email` | `VARCHAR(150)` | `NOT NULL UNIQUE` | Correo de inicio de sesión |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` | Contraseña cifrada con BCrypt |

#### `usuario_roles`
Tabla intermedia N:M entre `usuario` y `roles` mapeada mediante `@JoinTable` en `User`.

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `usuario_id` | `BIGINT` | `PRIMARY KEY (usuario_id, rol_id)`, `NOT NULL REFERENCES usuario(id) ON DELETE CASCADE` | Usuario |
| `rol_id` | `BIGINT` | `PRIMARY KEY (usuario_id, rol_id)`, `NOT NULL REFERENCES roles(id) ON DELETE RESTRICT` | Rol asignado |

---

### 3.2 Módulo `pos` (`co.superandes.pos.domain`)

#### `sucursal` (`Branch`)

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador de la sucursal |
| `nombre` | `VARCHAR(100)` | `NOT NULL UNIQUE` | Nombre de la sucursal |
| `ciudad` | `VARCHAR(100)` | `NOT NULL` | Ciudad de ubicación |

#### `venta` (`Sale`)

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador de la venta |
| `sucursal_id` | `BIGINT` | `NOT NULL REFERENCES sucursal(id)` | Sucursal donde se realizó |
| `cliente_id` | `BIGINT` | `NULL REFERENCES cliente(id)` | Cliente opcional (`crm`) |
| `usuario_id` | `BIGINT` | `NOT NULL REFERENCES usuario(id)` | Usuario auditoría (`shared`) |
| `fecha` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Fecha y hora de la venta |
| `total` | `NUMERIC(12, 2)` | `NOT NULL`, `CHECK (total >= 0)` | Total calculado en backend |

#### `detalle_venta` (`SaleItem`)

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador del ítem |
| `venta_id` | `BIGINT` | `NOT NULL REFERENCES venta(id) ON DELETE CASCADE` | Venta padre |
| `producto_id` | `BIGINT` | `NOT NULL REFERENCES producto(id)` | Producto vendido (`scm`) |
| `cantidad` | `INTEGER` | `NOT NULL`, `CHECK (cantidad > 0)` | Unidades vendidas |
| `precio_unitario` | `NUMERIC(12, 2)` | `NOT NULL`, `CHECK (precio_unitario >= 0)` | Precio histórico al vender |
| `costo_unitario` | `NUMERIC(12, 2)` | `NOT NULL`, `CHECK (costo_unitario >= 0)` | Costo histórico para margen bruto |

---

### 3.3 Módulo `scm` (`co.superandes.scm.domain`)

#### `proveedor` (`Supplier`)

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador del proveedor |
| `nombre` | `VARCHAR(150)` | `NOT NULL` | Razón social o nombre comercial |
| `contacto` | `VARCHAR(200)` | `NOT NULL` | Dato de contacto |
| `activo` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Baja lógica |

#### `producto` (`Product`)

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador del producto |
| `nombre` | `VARCHAR(150)` | `NOT NULL` | Nombre del producto |
| `categoria` | `VARCHAR(100)` | `NOT NULL` | Categoría (filtro de dashboard) |
| `costo` | `NUMERIC(12, 2)` | `NOT NULL`, `CHECK (costo >= 0)` | Costo actual de compra |
| `precio` | `NUMERIC(12, 2)` | `NOT NULL`, `CHECK (precio > 0)` | Precio actual de venta |
| `stock_minimo` | `INTEGER` | `NOT NULL`, `CHECK (stock_minimo >= 0)` | Umbral mínimo por sucursal |
| `proveedor_id` | `BIGINT` | `NOT NULL REFERENCES proveedor(id)` | Proveedor principal |
| `activo` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Baja lógica |

#### `inventario` (`Inventory`)

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador del registro |
| `producto_id` | `BIGINT` | `NOT NULL REFERENCES producto(id)` | Producto |
| `sucursal_id` | `BIGINT` | `NOT NULL REFERENCES sucursal(id)` | Sucursal (`pos`) |
| `cantidad` | `INTEGER` | `NOT NULL DEFAULT 0`, `CHECK (cantidad >= 0)` | Stock disponible no negativo |
| — | `UNIQUE` | `(producto_id, sucursal_id)` | Un registro único por par producto–sucursal |

#### `ajuste_inventario` (`InventoryAdjustment`)

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador del ajuste |
| `producto_id` | `BIGINT` | `NOT NULL REFERENCES producto(id)` | Producto ajustado |
| `sucursal_id` | `BIGINT` | `NOT NULL REFERENCES sucursal(id)` | Sucursal (`pos`) |
| `delta` | `INTEGER` | `NOT NULL`, `CHECK (delta <> 0)` | Variación positiva o negativa |
| `motivo` | `VARCHAR(255)` | `NOT NULL` | Justificación del ajuste manual |
| `usuario_id` | `BIGINT` | `NOT NULL REFERENCES usuario(id)` | Usuario auditoría (`shared`) |
| `fecha` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Fecha y hora del ajuste |

#### `pedido_compra` (`PurchaseOrder`)

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador del pedido |
| `proveedor_id` | `BIGINT` | `NOT NULL REFERENCES proveedor(id)` | Proveedor del pedido |
| `sucursal_id` | `BIGINT` | `NOT NULL REFERENCES sucursal(id)` | Sucursal destino (`pos`) |
| `usuario_id` | `BIGINT` | `NOT NULL REFERENCES usuario(id)` | Usuario creador/auditoría (`shared`) |
| `estado` | `VARCHAR(20)` | `NOT NULL`, `CHECK (estado IN ('PENDIENTE', 'APROBADO', 'RECIBIDO', 'CANCELADO'))` | Estado del ciclo de vida |
| `fecha_creacion` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Fecha de creación |
| `fecha_prometida` | `DATE` | `NOT NULL` | Fecha esperada de entrega |
| `fecha_entrega` | `DATE` | `NULL` | Fecha real al marcar `RECIBIDO` |

#### `detalle_pedido` (`PurchaseOrderItem`)

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador de la línea |
| `pedido_id` | `BIGINT` | `NOT NULL REFERENCES pedido_compra(id) ON DELETE CASCADE` | Pedido padre |
| `producto_id` | `BIGINT` | `NOT NULL REFERENCES producto(id)` | Producto solicitado |
| `cantidad` | `INTEGER` | `NOT NULL`, `CHECK (cantidad > 0)` | Cantidad pedida |
| — | `UNIQUE` | `(pedido_id, producto_id)` | Un producto por línea de pedido |

---

### 3.4 Módulo `crm` (`co.superandes.crm.domain`)

#### `cliente` (`Customer`)

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador del cliente |
| `nombre` | `VARCHAR(150)` | `NOT NULL` | Nombre completo |
| `documento` | `VARCHAR(50)` | `NOT NULL UNIQUE` | Documento único |
| `email` | `VARCHAR(150)` | `NOT NULL` | Correo electrónico obligatorio |
| `fecha_registro` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Fecha de registro |

---

### 3.5 Módulo `ai` (`co.superandes.ai.domain`)

#### `agent_log` (`AgentLog`)

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador de traza |
| `agente` | `VARCHAR(50)` | `NOT NULL` | Agente que ejecuta la acción |
| `accion` | `VARCHAR(100)` | `NOT NULL` | Acción o consulta ejecutada |
| `entrada` | `TEXT` | `NULL` | Parámetros o contexto de entrada |
| `salida` | `TEXT` | `NULL` | Resultado devuelto |
| `fecha` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Marca temporal |

#### `chat_log` (`ChatLog`)

| Columna | Tipo | Restricciones | Descripción |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identificador de conversación |
| `usuario_id` | `BIGINT` | `NOT NULL REFERENCES usuario(id)` | Usuario que consulta (`shared`) |
| `pregunta` | `TEXT` | `NOT NULL` | Pregunta realizada |
| `respuesta` | `TEXT` | `NOT NULL` | Respuesta generada |
| `herramientas_usadas` | `TEXT` | `NULL` | Herramientas invocadas por el chatbot |
| `fecha` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Marca temporal |
