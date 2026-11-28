# Contrato de endpoints por módulo: SuperAndes (F0-01)

Lista preliminar de endpoints de la API REST de **SuperAndes** para alinear backend y frontend antes de implementar cada fase. Los esquemas exactos de *request/response* se publican en Swagger UI (`/swagger-ui.html` y `/v3/api-docs`) antes de desarrollar cada módulo.

---

## 1. Convenciones generales

- **Autenticación:** Bearer JWT (`Authorization: Bearer <token>`) en todos los endpoints excepto `/health`, `/auth/login`, `/swagger-ui/**` y `/v3/api-docs/**`.
- **Roles del MVP:** `ADMIN` y `GERENTE`.
  - `ADMIN`: acceso completo a configuración, maestros, operaciones y administración.
  - `GERENTE`: consulta operativa, dashboard, reportes, agentes/chatbot y aprobación/gestión gerencial según reglas acordadas por módulo.
- **Formato uniforme de errores (`@ControllerAdvice`):**
  ```json
  {
    "timestamp": "2026-11-28T18:00:00Z",
    "status": 400,
    "error": "Bad Request",
    "message": "Descripción clara del error",
    "path": "/ventas"
  }
  ```
- **Salidas de IA:** toda respuesta generada por agentes o chatbot incluye indicador de origen IA y la etiqueta `"Generado por IA – requiere validación humana"`.

---

## 2. `shared` — Sistema y Autenticación (`F0-03`, `F1-01`, `F1-02`)

| Método | Ruta | Acceso | Descripción | RF |
|---|---|---|---|---|
| `GET` | `/health` | Público | Estado de salud del backend | `F0-03` |
| `POST` | `/auth/login` | Público | Autenticación con `email` y `password`; devuelve JWT y roles | `RF-01` |

---

## 3. `scm` — Proveedores, Productos, Inventario y Pedidos (`F1-03`–`F1-05`, `F2-03`, `F3-06`)

### Proveedores
| Método | Ruta | Acceso | Descripción | RF |
|---|---|---|---|---|
| `GET` | `/proveedores` | Autenticado | Listar proveedores (filtro opcional `activo`) | `RF-03` |
| `GET` | `/proveedores/{id}` | Autenticado | Consultar detalle de un proveedor | `RF-03` |
| `POST` | `/proveedores` | `ADMIN` | Crear proveedor | `RF-03` |
| `PUT` | `/proveedores/{id}` | `ADMIN` | Actualizar proveedor | `RF-03` |
| `PATCH` | `/proveedores/{id}/desactivar` | `ADMIN` | Baja lógica (`activo = false`) | `RF-03` |

### Productos
| Método | Ruta | Acceso | Descripción | RF |
|---|---|---|---|---|
| `GET` | `/productos` | Autenticado | Listar productos (filtros: `categoria`, `proveedorId`, `activo`) | `RF-02` |
| `GET` | `/productos/{id}` | Autenticado | Consultar detalle de un producto | `RF-02` |
| `POST` | `/productos` | `ADMIN` | Crear producto (`costo >= 0`, `precio > 0`, `stockMinimo >= 0`) | `RF-02` |
| `PUT` | `/productos/{id}` | `ADMIN` | Actualizar producto | `RF-02` |
| `PATCH` | `/productos/{id}/desactivar` | `ADMIN` | Baja lógica (`activo = false`) | `RF-02` |

### Inventario y ajustes
| Método | Ruta | Acceso | Descripción | RF |
|---|---|---|---|---|
| `GET` | `/inventario` | Autenticado | Consultar stock por producto y sucursal (filtros: `sucursalId`, `productoId`, `bajoMinimo`) | `RF-04` |
| `POST` | `/inventario/ajustes` | `ADMIN`, `GERENTE` | Ajuste manual con `delta` y `motivo`; prohíbe stock negativo | `RF-04` |
| `GET` | `/inventario/ajustes` | Autenticado | Historial de ajustes (filtros: `sucursalId`, `productoId`) | `RF-04` |

### Pedidos de compra
| Método | Ruta | Acceso | Descripción | RF |
|---|---|---|---|---|
| `GET` | `/pedidos-compra` | Autenticado | Listar pedidos (filtros: `estado`, `sucursalId`, `proveedorId`) | `RF-05` |
| `GET` | `/pedidos-compra/{id}` | Autenticado | Detalle del pedido e ítems | `RF-05` |
| `POST` | `/pedidos-compra` | `ADMIN`, `GERENTE` | Crear pedido en estado `PENDIENTE` con `fechaPrometida` | `RF-05` |
| `PATCH` | `/pedidos-compra/{id}/aprobar` | `ADMIN`, `GERENTE` | Transición `PENDIENTE → APROBADO` | `RF-05` |
| `PATCH` | `/pedidos-compra/{id}/recibir` | `ADMIN`, `GERENTE` | Transición `APROBADO → RECIBIDO`; registra `fechaEntrega` e incrementa inventario en una transacción | `RF-05` |
| `PATCH` | `/pedidos-compra/{id}/cancelar` | `ADMIN`, `GERENTE` | Transición `PENDIENTE` o `APROBADO → CANCELADO` | `RF-05` |

### Reporte CSV de inventario crítico
| Método | Ruta | Acceso | Descripción | RF |
|---|---|---|---|---|
| `GET` | `/reportes/inventario-critico` | Autenticado | Descarga CSV (`text/csv`) de productos en stock 0 o bajo mínimo | `RF-17` |

---

## 4. `pos` — Sucursales y Ventas (`F2-01`, `F2-02`, `F3-06`)

| Método | Ruta | Acceso | Descripción | RF |
|---|---|---|---|---|
| `GET` | `/sucursales` | Autenticado | Listar las sucursales disponibles | `RF-06` |
| `POST` | `/ventas` | `ADMIN`, `GERENTE` | Registrar venta transaccional (valida stock > 0 y suficiente, toma precio/costo del catálogo, descuenta stock atómicamente, calcula total) | `RF-06`, `RF-07` |
| `GET` | `/ventas` | Autenticado | Historial de ventas (filtros: `desde`, `hasta`, `sucursalId`, `clienteId`) | `RF-08` |
| `GET` | `/ventas/{id}` | Autenticado | Detalle completo de una venta con sus ítems | `RF-08` |
| `GET` | `/reportes/ventas-sucursal` | Autenticado | Descarga CSV (`text/csv`) de ventas por sucursal (filtros: `desde`, `hasta`, `sucursalId`) | `RF-17` |

---

## 5. `crm` — Clientes (`F1-06`)

| Método | Ruta | Acceso | Descripción | RF |
|---|---|---|---|---|
| `GET` | `/clientes` | Autenticado | Listar/buscar clientes (filtro opcional `documento`) | `RF-09` |
| `GET` | `/clientes/{id}` | Autenticado | Consultar detalle de cliente | `RF-09` |
| `POST` | `/clientes` | `ADMIN`, `GERENTE` | Crear cliente (`documento` único, `email` obligatorio) | `RF-09` |
| `GET` | `/clientes/{id}/compras` | Autenticado | Historial de compras del cliente alimentado por el POS | `RF-09` |

---

## 6. `dashboard` — KPIs y Gráficos (`F3-01`–`F3-04`)

Todos los endpoints aceptan filtros opcionales `desde`, `hasta`, `sucursalId` y `categoria`.

| Método | Ruta | Acceso | Descripción | RF |
|---|---|---|---|---|
| `GET` | `/dashboard/kpis` | Autenticado | Devuelve los 8 KPIs calculados con definición, fórmula, periodo, fuente e interpretación | `RF-10`, `RF-11` |
| `GET` | `/dashboard/graficos/ventas-sucursal` | Autenticado | Serie para gráfico de ventas por sucursal | `RF-10` |
| `GET` | `/dashboard/graficos/ventas-diarias` | Autenticado | Serie para gráfico de ventas diarias | `RF-10` |
| `GET` | `/dashboard/graficos/top-productos` | Autenticado | Serie para gráfico de top 10 productos | `RF-10` |

---

## 7. `ai` — Agentes de IA y Chatbot (`F4-03`–`F4-08`)

| Método | Ruta | Acceso | Descripción | RF |
|---|---|---|---|---|
| `POST` | `/ia/agentes/inventario/analizar` | Autenticado | Ejecuta el Agente de Inventario (consulta tendencia al Agente Comercial, prioriza por cobertura en días, registra en `agent_log`) | `RF-12`, `RF-14` |
| `POST` | `/ia/agentes/comercial/analizar` | Autenticado | Ejecuta el Agente Comercial (ventas, tendencias y baja rotación, registra en `agent_log`) | `RF-13` |
| `POST` | `/ia/agentes/inventario/aprobar-pedido` | `ADMIN`, `GERENTE` | Convierte una recomendación aprobada por un humano en pedido de compra vía `PurchaseOrderService` | `RF-15` |
| `GET` | `/ia/agentes/logs` | Autenticado | Consultar historial de ejecuciones e interacciones en `agent_log` | `RF-14` |
| `POST` | `/ia/chatbot/preguntar` | Autenticado | Consulta en lenguaje natural con *function calling* sobre datos reales y respaldo determinista; registra en `chat_log` | `RF-16` |
| `GET` | `/ia/chatbot/historial` | Autenticado | Consultar historial de consultas en `chat_log` | `RF-16` |
