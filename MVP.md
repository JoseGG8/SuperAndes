# MVP: Sistema ERP inteligente para la cadena de supermercados "SuperAndes"

**Asignatura:** Fundamentos de Sistemas de Información
**Escenario:** A. Cadena de supermercados
**Tipo de sistema:** ERP (SCM + POS) con CRM básico integrado
**Equipo:** Jose (backend) y Jerónimo (frontend)
**Fecha límite de entrega:** 4 de diciembre de 2026

---

## 1. Contexto y problema

**SuperAndes** es una cadena ficticia de supermercados con 3 sucursales. La dirección no cuenta con información consolidada de ventas, inventarios y proveedores, lo que produce dos problemas concretos:

1. **Agotamiento** de productos de alta demanda.
2. **Exceso de inventario** y baja rotación en otros productos.

### Justificación del sistema seleccionado

Se elige un **ERP** porque el problema nace de la integración de tres procesos: ventas, inventario y compras a proveedores. Se incorpora un **CRM básico** (gestión de clientes) únicamente para medir clientes recurrentes y asociar ventas a clientes.

## 2. Objetivo

Construir un sistema web funcional, desplegado en nube gratuita, que integre gestión de inventarios, ventas, proveedores y clientes con un chatbot, dos agentes de IA y un dashboard gerencial, apoyando la detección temprana de agotamientos y productos de baja rotación.

## 3. Alcance

### 3.1 Incluido

| Módulo | Contenido del MVP |
|---|---|
| **SCM** (cadena de suministro) | CRUD de productos (baja lógica) y proveedores; inventario por producto y sucursal con ajuste manual; pedidos de compra con estados `PENDIENTE → APROBADO → RECIBIDO / CANCELADO` |
| **POS** (punto de venta) | Registro de ventas con varios ítems por sucursal, cliente opcional, historial con filtros |
| **CRM** (clientes) | Crear y consultar clientes; historial de compras alimentado por el POS |
| **Dashboard gerencial** | 8 KPI, 3 gráficos, filtros, interpretación y definición de cada KPI visible |
| **IA** | Chatbot con *function calling* y 2 agentes (Inventario y Comercial) con interacción registrada |
| **Reportes** | Exportación CSV de inventario crítico y de ventas por sucursal |
| **Seguridad** | Login JWT con roles `ADMIN` y `GERENTE` |

### 3.2 Fuera del alcance

Devoluciones, facturación, múltiples monedas, recuperación de contraseña, notificaciones por correo, tiempo real, aplicación móvil, roles granulares por módulo, segmentación automática de clientes, puntos de fidelización y PQR.

## 4. Flujo de negocio principal (extremo a extremo)

```
Venta registrada → descuenta stock → stock < mínimo
  → Agente de Inventario genera recomendación de reposición (con justificación)
  → Humano aprueba → se crea Pedido de compra al proveedor
  → Pedido marcado como recibido → stock aumenta
  → KPI del dashboard se actualizan
```

Este flujo cubre el requisito de flujo de negocio completo, la integración de los agentes, el dashboard alimentado por datos reales y la supervisión humana de las recomendaciones de IA.

## 5. Arquitectura y despliegue

### 5.1 Arquitectura lógica

Monolito modular: una sola aplicación Spring Boot con paquetes independientes por módulo.

```
backend/src/main/java/co/superandes/
├── shared/      → autenticación (JWT), manejo de errores, auditoría
├── scm/         → productos, proveedores, inventario, pedidos de compra
├── pos/         → ventas, detalle de venta, sucursales
├── crm/         → clientes
├── dashboard/   → KPI consolidados (solo lectura)
└── ai/          → agentes, chatbot, cliente LLM, agent_log, chat_log
```

**Reglas de comunicación entre módulos**

- Un módulo no accede a los repositorios de otro; solo usa sus *services* públicos.
- `dashboard` y `ai` son de solo lectura sobre los demás módulos. La única escritura de IA es crear un pedido de compra, mediante `PurchaseOrderService`, tras la aprobación humana.
- Al registrar una venta, `pos` descuenta stock y registra la compra del cliente **dentro de una misma transacción**.

### 5.2 Despliegue (capas gratuitas)

```
[React + Vite]  ──HTTPS──►  [Spring Boot API]  ──JDBC──►  [PostgreSQL]
    Vercel                    Render (Docker)                Supabase
                                   │
                                   └──► API de LLM (Gemini o Groq, capa gratuita)
```

**Consideraciones técnicas**

| Tema | Decisión |
|---|---|
| Java en Render | Requiere `Dockerfile`; limitar la JVM (`-Xmx350m`) por los ~512 MB de RAM |
| Cold start | El servicio gratuito se duerme tras ~15 min; usar un ping periódico y despertarlo antes de capturas y demostración |
| Supabase | Usar la cadena de conexión del *pooler* (la directa suele ser solo IPv6); Supabase se usa solo como PostgreSQL |
| Esquema y datos | Migraciones con **Flyway** (V1 esquema, V2 datos semilla) |
| LLM | Clave solo en variables de entorno de Render; caché de resultados; respaldo determinista si el LLM falla |
| Condiciones de capas gratuitas | Verificar las condiciones vigentes de Render, Supabase y del proveedor de LLM |

### 5.3 Stack tecnológico

| Capa | Tecnología |
|---|---|
| Frontend | React + Vite, React Router, Tailwind o MUI, Recharts, axios |
| Backend | Spring Boot (Web, Data JPA, Security, Validation), Flyway, springdoc-openapi |
| Base de datos | PostgreSQL (Supabase) |
| IA | API de LLM con *function calling* |
| Despliegue | Vercel (frontend), Render con Docker (backend) |
| Pruebas | JUnit 5, Mockito |

## 6. Requerimientos funcionales

| ID | Requerimiento | Módulo |
|---|---|---|
| RF-01 | Autenticación con JWT y roles `ADMIN` y `GERENTE` | shared |
| RF-02 | CRUD de productos con baja lógica (costo, precio, categoría, proveedor, stock mínimo) | SCM |
| RF-03 | CRUD de proveedores | SCM |
| RF-04 | Consulta de inventario por producto y sucursal, y ajuste manual con motivo | SCM |
| RF-05 | Gestión de pedidos de compra: crear, aprobar, recibir y cancelar, con fecha prometida y fecha real | SCM |
| RF-06 | Registro de ventas con varios ítems, sucursal y cliente opcional; total calculado en backend | POS |
| RF-07 | Validación de stock suficiente y cantidades mayores a cero; precios tomados del catálogo | POS |
| RF-08 | Historial y detalle de ventas con filtros por fecha y sucursal | POS |
| RF-09 | Crear y consultar clientes | CRM |
| RF-10 | Dashboard con 8 KPI, 3 gráficos y filtros (fechas, sucursal, categoría) | Dashboard |
| RF-11 | Texto de interpretación y definición/fórmula visible de cada KPI | Dashboard |
| RF-12 | Agente de Inventario: detecta productos bajo mínimo y recomienda reposición con justificación | IA |
| RF-13 | Agente Comercial: analiza ventas, tendencias y baja rotación, y sugiere acciones | IA |
| RF-14 | Interacción entre agentes: el Agente de Inventario consulta la tendencia al Agente Comercial y ajusta la cantidad sugerida | IA |
| RF-15 | Aprobación humana de recomendaciones y creación del pedido de compra | IA / SCM |
| RF-16 | Chatbot en lenguaje natural sobre datos reales; indica explícitamente cuando no tiene información | IA |
| RF-17 | Reportes CSV de inventario crítico y de ventas por sucursal | SCM / POS |

## 7. Requerimientos no funcionales

| Requisito | Cómo se cumple |
|---|---|
| Usabilidad | Layout con sidebar de 4 áreas, navegación consistente, mensajes claros, estados de carga y vacío |
| Seguridad | JWT, BCrypt, Bean Validation, CORS restringido, consultas parametrizadas (JPA), secretos solo en variables de entorno |
| Integridad | Transacciones atómicas en ventas y recepción de pedidos; stock no negativo; restricciones FK y CHECK |
| Mantenibilidad | Backend en capas y paquetes por módulo; frontend organizado por módulos |
| Trazabilidad | Tablas `agent_log` y `chat_log`; auditoría de ventas y pedidos (usuario y fecha) |
| Confiabilidad | `@ControllerAdvice` con errores JSON uniformes; manejo de errores en React; tiempos límite y respaldo para el LLM |
| Privacidad | Datos 100 % ficticios; `.env.example` sin credenciales; ningún secreto en el repositorio |
| Transparencia de IA | Etiqueta *"Generado por IA – requiere validación humana"* en toda salida de IA; ninguna recomendación se ejecuta sin aprobación |

## 8. Indicadores clave (KPI)

| # | KPI | Fórmula | Periodo | Fuente |
|---|---|---|---|---|
| 1 | Ventas totales | Σ `venta.total` | Filtro de fechas | `venta` |
| 2 | Ticket promedio | Ventas totales / número de ventas | Filtro de fechas | `venta` |
| 3 | Margen bruto % | (Ventas − Σ cantidad × costo) / Ventas × 100 | Filtro de fechas | `detalle_venta`, `producto` |
| 4 | Nivel de agotamiento % | Productos con stock = 0 / productos activos × 100 | Estado actual | `inventario`, `producto` |
| 5 | Productos de baja rotación | Productos con ventas menores al umbral (por defecto 5 unidades) en 30 días | Últimos 30 días | `detalle_venta` |
| 6 | Cumplimiento de pedidos % | Pedidos entregados a tiempo / pedidos que debían entregarse × 100 | Filtro de fechas | `pedido_compra` |
| 7 | Clientes recurrentes | Clientes con más de una compra en el periodo | Filtro de fechas | `venta` |
| 8 | Rotación de inventario | Costo de ventas / inventario promedio | Filtro de fechas | `detalle_venta`, `inventario` |

**Gráficos:** (1) ventas por sucursal, (2) ventas diarias, (3) top 10 productos.

Los KPI se calculan mediante consultas SQL verificables y se prueban con JUnit contra los datos semilla.

## 9. Agentes de IA

Cada agente combina **funciones deterministas en Java (consultas verificables)** con un **LLM que explica y redacta**, de modo que las cifras provienen siempre de los datos y no del modelo.

### Agente 1. Analista de inventario (SCM)

- **Herramientas:** `productosBajoMinimo()`, `stockPorSucursal()`, `proveedorDe(producto)`.
- **Criterio de prioridad:** cobertura en días = stock actual / venta diaria promedio.
- **Salida:** lista priorizada con cantidad sugerida, justificación y botón "Aprobar y crear pedido".

### Agente 2. Analista comercial (POS + CRM)

- **Herramientas:** `ventasPorSucursal()`, `ventasPorProducto()`, `tendencia(producto, días)`, `bajaRotacion()`.
- **Salida:** tendencias y acciones sugeridas, contrastables con el dashboard.

### Interacción entre agentes

El Agente de Inventario consulta al Agente Comercial la tendencia de cada producto crítico. Si es creciente, aumenta la cantidad de reposición; si es decreciente, la reduce. Cada llamada queda registrada en `agent_log`.

## 10. Chatbot

- LLM con *function calling* sobre los mismos servicios de negocio que usan el dashboard y los agentes, lo que garantiza coherencia entre las tres vías de consulta.
- **Herramientas:** productos más vendidos, riesgo de agotamiento, sucursal con menores ventas, proveedores con pedidos pendientes, valor de cualquier KPI.
- Si no hay datos o la pregunta está fuera de alcance, responde que no tiene información.
- Historial en `chat_log`.
- Batería de pruebas: 8 a 10 preguntas fijas, incluidas 2 sin respuesta posible.

## 11. Modelo de datos preliminar

| Entidad | Atributos principales |
|---|---|
| `usuario` | id, email, password_hash, rol |
| `sucursal` | id, nombre, ciudad |
| `proveedor` | id, nombre, contacto, activo |
| `producto` | id, nombre, categoría, costo, precio, stock_minimo, proveedor_id, activo |
| `inventario` | producto_id, sucursal_id, cantidad (único por par) |
| `ajuste_inventario` | id, producto_id, sucursal_id, delta, motivo, usuario_id, fecha |
| `pedido_compra` | id, proveedor_id, sucursal_id, estado, fecha_creacion, fecha_prometida, fecha_entrega |
| `detalle_pedido` | id, pedido_id, producto_id, cantidad |
| `cliente` | id, nombre, documento, email, fecha_registro |
| `venta` | id, sucursal_id, cliente_id (nulo), usuario_id, fecha, total |
| `detalle_venta` | id, venta_id, producto_id, cantidad, precio_unitario, costo_unitario |
| `agent_log` | id, agente, accion, entrada, salida, fecha |
| `chat_log` | id, usuario_id, pregunta, respuesta, herramientas_usadas, fecha |

`detalle_venta` guarda el costo y el precio al momento de la venta para que el margen histórico no cambie si se modifica el producto.

## 12. Datos de demostración (Flyway V2)

3 sucursales, ~40 productos, 5 proveedores, ~30 clientes y ~400 ventas de los últimos 60 días. Se incluyen deliberadamente productos con stock 0 o bajo el mínimo, productos de baja rotación y pedidos entregados tarde, para que los KPI y los agentes produzcan resultados verificables.

## 13. Cobertura de la rúbrica

| Criterio (puntos) | Cobertura en el MVP |
|---|---|
| Análisis del problema y pertinencia (10) | Agotamiento y baja rotación; justificación del ERP con CRM integrado |
| Funcionalidad y gestión de datos (20) | CRUD en SCM y CRM, ventas transaccionales y flujo completo venta → reposición → recepción |
| IA y chatbot (15) | *Function calling* sobre datos reales y manejo explícito de "sin información" |
| Dos agentes (15) | Roles diferenciados, interacción definida y trazabilidad en `agent_log` |
| Dashboard y KPI (15) | 8 KPI con fórmula, calculados por SQL y verificados con datos semilla |
| Código, repositorio y reproducibilidad (10) | Monorepo, paquetes por módulo, README, `.env.example`, Flyway, historial de prompts |
| Informe y evidencias (10) | Plantilla de informe y capturas registradas durante el desarrollo |
| Seguridad, validaciones y pruebas (5) | JWT, validaciones, errores uniformes y pruebas JUnit de KPI, agentes y endpoints |

## 14. Riesgos principales

| Riesgo | Mitigación |
|---|---|
| Memoria insuficiente o cold start en Render | JVM limitada, ping periódico, despertar el servicio antes de demostrar |
| Cuota del LLM agotada | Caché, pocas llamadas y respuesta determinista de respaldo con los datos de las herramientas |
| Desalineación backend–frontend | Contrato OpenAPI publicado antes de implementar cada módulo |
| Publicar secretos por error | `.gitignore` y `.env.example` desde el primer commit; revisión final del historial |
| Tiempo insuficiente | Prioridades de recorte definidas en el plan de ejecución |