# Informe técnico — SuperAndes: Sistema ERP Inteligente para Supermercados (Secciones 1–11, 14 y 15)

> Documento redactado para cubrir los entregables **F6-03** (secciones 1 a 8) y **F6-04** (secciones 9, 10, 11, 14 y 15) de [plan_trabajo.md](plan_trabajo.md). Las secciones 12, 13, 16, 17 y 18 corresponden a capturas de interfaz, usabilidad y empaquetado final junto al frontend.

---

## 1. Portada

- **Título del proyecto:** SuperAndes — Sistema ERP Inteligente (SCM + POS + CRM) con Agentes de IA, Chatbot Gerencial y Dashboard de KPI
- **Asignatura:** Fundamentos de Sistemas de Información
- **Escenario:** A — Cadena de supermercados (3 sucursales ficticias: *Sede Centro*, *Sede Norte* y *Sede Poblado*)
- **Integrantes:**
  - **Jose Luis Gil** (`JoseGG8`) — Arquitectura backend, base de datos PostgreSQL/Flyway, API REST, módulo de IA (agentes y chatbot), pruebas y despliegue en Render/Supabase.
  - **Jerónimo** — Interfaz web React + Vite, consumo de API/OpenAPI, visualizaciones gerenciales y despliegue en Vercel.
- **Fecha de entrega:** 4 de diciembre de 2026
- **Repositorio:** `https://github.com/JoseGG8/SuperAndes`

---

## 2. Resumen ejecutivo

**SuperAndes** es un sistema web de planificación de recursos empresariales (**ERP**) orientado a una cadena ficticia de supermercados de tres sedes, diseñado bajo una arquitectura de monolito modular en Java 21 + Spring Boot 4.0.10 sobre PostgreSQL 16 (y cliente web definido en React + Vite). El sistema unifica la gestión de la cadena de suministro (**SCM**: proveedores, catálogo de productos con baja lógica, inventario multisede con control atómico de stock y flujo de pedidos de compra), el punto de venta (**POS**: ventas transaccionales multiproducto con precios e históricos inmutables de costo), y un **CRM** básico para seguimiento de clientes recurrentes.

Sobre esa base transaccional operan en modo solo lectura un **dashboard gerencial** con 8 indicadores clave (**KPI**) y 3 series gráficas, exportación de reportes **CSV**, **dos agentes analíticos de IA** (*Agente Comercial* y *Agente de Inventario* con interacción trazable entre sí) y un **chatbot en lenguaje natural** con *function calling*. Todas las cifras provienen de consultas deterministas y verificables en código/SQL, todas las salidas de IA incluyen la marca *"Generado por IA – requiere validación humana"* y ninguna orden de reposición se ejecuta sin aprobación humana explícita.

---

## 3. Descripción del problema

En las operaciones minoristas con múltiples puntos de venta, la ausencia de integración entre caja (POS), bodega/compras (SCM) y registro de clientes (CRM) genera desalineación entre la demanda real y el abastecimiento. En el escenario de SuperAndes, esta desconexión provoca dos problemáticas operativas centrales:

1. **Agotamiento en productos de alta rotación:** al no existir visibilidad consolidada del stock por sucursal ni alertas priorizadas según la velocidad de venta reciente, los artículos críticos llegan a stock cero (*Sede Centro*, *Sede Norte* o *Sede Poblado*), produciendo pérdida directa de ventas y deterioro del servicio.
2. **Exceso de inventario y baja rotación:** sin seguimiento sistemático de productos estancados ni ajuste de reposición según la tendencia comercial, se inmoviliza capital en referencias con demanda mínima (< 5 unidades en 30 días) mientras faltan unidades en los productos de mayor salida.

Adicionalmente, las decisiones gerenciales suelen depender de consolidaciones manuales propensas a error, sin trazabilidad histórica de márgenes ni control estricto de los estados de compra a proveedores.

---

## 4. Justificación del sistema seleccionado (ERP con CRM integrado)

Se seleccionó un **ERP modular (SCM + POS)** complementado con un **CRM básico** porque las fallas detectadas no se originan en un único departamento aislado, sino en la ruptura del ciclo completo de negocio:

```text
Venta en POS ──► Descuento atómico en Inventario (SCM) ──► Stock crítico
     │                                                          │
     ▼                                                          ▼
Historial CRM ◄── KPIs Dashboard ◄── Trazabilidad ◄── Agente Inventario + Comercial
                                                            │
                                                            ▼ (Aprobación humana)
                                                  Pedido de compra ──► Recepción ──► Stock
```

- Un **POS aislado** registraría ingresos pero no impediría ventas sin existencias ni actualizaría el inventario por sede en la misma transacción.
- Un **SCM aislado** carecería del ritmo diario de ventas y del margen bruto histórico real (`precio_unitario` y `costo_unitario` al momento de la venta).
- El **CRM mínimo integrado** (registro único por documento y vínculo opcional en `venta`) evita sobredimensionar el alcance (sin puntos, PQR ni segmentación compleja) mientras habilita la medición exacta del KPI de **clientes recurrentes**.
- La incorporación de **IA asistida con respaldo determinista** agrega análisis priorizado por cobertura en días y consultas gerenciales en lenguaje natural sin delegar cálculos financieros al modelo de lenguaje.

---

## 5. Objetivos

### 5.1 Objetivo general
Construir y desplegar un sistema ERP web inteligente, modular y verificable para la cadena SuperAndes, que integre SCM, POS y CRM básico con un dashboard de KPIs, reportes CSV, dos agentes de IA colaborativos y un chatbot sobre datos reales, garantizando integridad transaccional y supervisión humana.

### 5.2 Objetivos específicos
1. **Modelar e implementar la base relacional en PostgreSQL** con migraciones versionadas en Flyway (`V1` esquema e invariantes `CHECK`/`UNIQUE`/`FK`; `V2` datos semilla deterministas de 3 sucursales, 40 productos, 5 proveedores, 30 clientes, 10 pedidos y 400 ventas).
2. **Desarrollar los módulos transaccionales `scm`, `pos` y `crm`** asegurando atomicidad en ventas (sin stock negativo), precios/costos tomados desde catálogo y máquina de estados estricta en pedidos de compra (`PENDIENTE → APROBADO → RECIBIDO / CANCELADO`).
3. **Construir el módulo `dashboard` de solo lectura** con los 8 KPIs exigidos (definición, fórmula, periodo, fuente e interpretación), 3 gráficos filtrables por fechas, sucursal y categoría, y exportación CSV segura contra inyección de fórmulas.
4. **Integrar la capa de IA (`ai`)** con cliente LLM resiliente (timeouts, caché TTL y respaldo determinista), trazabilidad persistente (`agent_log` y `chat_log`), interacción entre el Agente de Inventario y el Agente Comercial, aprobación humana previa a crear pedidos y chatbot con *function calling* capaz de declarar ausencia de información.
5. **Garantizar calidad, seguridad y reproducibilidad** mediante JWT con BCrypt, roles `ADMIN`/`GERENTE`, CORS restringido, documentación OpenAPI/Swagger (`/v3/api-docs`), auditoría de seguridad y batería de **128 pruebas automatizadas JUnit/Mockito/MockMvc/PostgreSQL**.

---

## 6. Requerimientos funcionales y no funcionales

### 6.1 Requerimientos funcionales

| ID | Requerimiento | Módulo | Estado |
|---|---|---|---|
| **RF-01** | Autenticación con JWT (`HS256`) y roles `ADMIN` y `GERENTE` | `shared` | Implementado y probado |
| **RF-02** | CRUD de productos con baja lógica (`activo`), costo, precio, categoría, proveedor y stock mínimo | `scm` | Implementado y probado |
| **RF-03** | CRUD de proveedores con baja lógica | `scm` | Implementado y probado |
| **RF-04** | Consulta de inventario por producto y sucursal, y ajuste manual con motivo (`delta ≠ 0`, sin stock negativo) | `scm` | Implementado y probado |
| **RF-05** | Pedidos de compra: crear, aprobar, recibir (incremento único de stock) y cancelar | `scm` | Implementado y probado |
| **RF-06** | Registro de ventas multiproducto con sucursal y cliente opcional; total calculado en backend | `pos` | Implementado y probado |
| **RF-07** | Validación de stock suficiente, cantidades positivas y toma de precios/costos del catálogo | `pos` | Implementado y probado |
| **RF-08** | Historial y detalle de ventas con filtros por fecha, sucursal y cliente | `pos` | Implementado y probado |
| **RF-09** | Crear y consultar clientes (`documento` único) e historial de compras alimentado por POS | `crm` / `pos` | Implementado y probado |
| **RF-10** | Dashboard con 8 KPI, 3 gráficos y filtros (`desde`, `hasta`, `sucursalId`, `categoria`) | `dashboard` | Implementado y probado |
| **RF-11** | Metadatos visibles por KPI (definición, fórmula, periodo, fuente e interpretación) | `dashboard` | Implementado y probado |
| **RF-12** | Agente de Inventario: detecta stock crítico y recomienda reposición priorizada con justificación | `ai` | Implementado y probado |
| **RF-13** | Agente Comercial: analiza ventas por sucursal/producto, tendencias y baja rotación | `ai` | Implementado y probado |
| **RF-14** | Interacción entre agentes: Inventario consulta tendencia al Comercial, ajusta cantidad y registra en `agent_log` | `ai` | Implementado y probado |
| **RF-15** | Aprobación humana explícita para convertir recomendación en pedido mediante `PurchaseOrderService` | `ai` / `scm` | Implementado y probado |
| **RF-16** | Chatbot en lenguaje natural sobre servicios reales; declara explícitamente cuando no hay información | `ai` | Implementado y probado |
| **RF-17** | Exportación CSV UTF-8 con BOM de inventario crítico y ventas por sucursal | `scm` / `pos` | Implementado y probado |

### 6.2 Requerimientos no funcionales

- **Arquitectura y mantenibilidad:** monolito modular con 6 paquetes (`shared`, `scm`, `pos`, `crm`, `dashboard`, `ai`), separación controller–service–repository–DTO, sin exponer entidades JPA ni acceder a repositorios de otro módulo.
- **Integridad de datos:** transacciones `@Transactional` en ventas y recepciones, actualización atómica `cantidad = cantidad - :n WHERE cantidad >= :n`, bloqueo pesimista `PESSIMISTIC_WRITE` en transiciones de pedidos, restricciones `CHECK` en PostgreSQL y `ddl-auto=validate`.
- **Seguridad:** contraseñas cifradas con BCrypt, JWT firmado con secreto ≥ 32 bytes por entorno, CORS explícito (prohibido `*`), consultas 100 % parametrizadas y manejo global de errores JSON uniformes (`GlobalExceptionHandler`).
- **Confiabilidad y transparencia de IA:** tiempos límite HTTP, caché TTL en memoria, respaldo determinista completo ante indisponibilidad del LLM, etiqueta visible *"Generado por IA – requiere validación humana"* y trazabilidad en `agent_log` y `chat_log`.
- **Restricciones de nube gratuita:** contenedor Docker multi-etapa con JVM acotada (`-Xmx350m`) compatible con Render Free y conexión a PostgreSQL por *pooler* en Supabase.

---

## 7. Stack tecnológico

| Capa | Tecnología seleccionada | Propósito en SuperAndes |
|---|---|---|
| **Lenguaje y Runtime** | Java 21 (Eclipse Temurin JDK/JRE Alpine) | Ejecución del backend y uso de `record`, *text blocks* y `java.net.http.HttpClient` |
| **Framework Backend** | Spring Boot 4.0.10 (Web MVC, Data JPA, Security, Validation, JDBC) | API REST, seguridad stateless, transacciones y acceso relacional |
| **Base de Datos y Migraciones** | PostgreSQL 16 + Flyway + Hibernate 7 (`validate`) | Persistencia relacional, restricciones de integridad y versionamiento SQL (`V1`, `V2`) |
| **Documentación API** | `springdoc-openapi-starter-webmvc-ui` 3.0.3 | Especificación OpenAPI 3 (`/v3/api-docs`, 33 rutas) y Swagger UI |
| **Autenticación** | `jjwt` 0.13.0 + Spring Security BCrypt | Emisión y validación de JWT HMAC-SHA256 |
| **Integración IA** | `RestClient` + proveedor OpenAI Chat Completions compatible (variable `LLM_BASE_URL` / `LLM_API_KEY`) | *Function calling* y redacción ejecutiva sin dependencias pesadas adicionales |
| **Frontend (arquitectura cliente)** | React + Vite, React Router, axios, Recharts | Stack definido en [MVP.md](MVP.md) para la interfaz web modular por áreas y gráficos gerenciales (a integrar en módulo `frontend`) |
| **Pruebas** | JUnit 5, Mockito, `MockMvc`, `MockRestServiceServer` | Pruebas unitarias, de seguridad WebMvc, cliente HTTP y de integración contra PostgreSQL |
| **Contenerización y Despliegue** | Docker / Docker Compose, Render (API), Supabase (PostgreSQL), Vercel (Frontend) | Entorno reproducible local y despliegue en capa gratuita |

---

## 8. Modelo de datos y Diagrama Entidad–Relación

El esquema en PostgreSQL consta de **15 tablas** definidas en [V1__init_schema.sql](../backend/src/main/resources/db/migration/V1__init_schema.sql) (incluyendo seguridad `usuario`, `roles`, `usuario_roles` y las tablas de negocio/IA). Para preservar la independencia modular en JPA, las relaciones entre módulos se enlazan en PostgreSQL con llaves foráneas reales y en Java mediante identificadores escalares (`Long`).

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

*(El diccionario completo de columnas, restricciones `CHECK`, índices y tipos Java está documentado en [modelo_datos.md](modelo_datos.md)).*

---

## 9. Descripción de módulos funcionales implementados

1. **`shared` (Seguridad, salud y errores):**
   - `POST /auth/login` autentica usuarios BCrypt y entrega un JWT con roles y expiración (`86400000 ms` por defecto).
   - `GET /health` expone estado operativo público para monitoreo y Render.
   - `GlobalExceptionHandler` centraliza respuestas uniformes JSON (`timestamp`, `status`, `error`, `message`, `path` y `fieldErrors`) para códigos `400`, `401`, `403`, `404`, `405`, `409` y `500` sin filtrar trazas internas.
2. **`scm` (Cadena de suministro):**
   - CRUD completo de `/proveedores` y `/productos` (mutaciones restringidas a `ADMIN`, baja lógica mediante `activo = false`, validación `costo >= 0`, `precio > 0`).
   - `/inventario` permite filtrar por sucursal, producto o bajo mínimo; `/inventario/ajustes` aplica variaciones atómicas con registro obligatorio de motivo y usuario.
   - `/pedidos-compra` controla el ciclo `PENDIENTE → APROBADO → RECIBIDO / CANCELADO` bajo bloqueo pesimista (`SELECT ... FOR UPDATE`), incrementando el inventario una sola vez al recibir.
   - `GET /reportes/inventario-critico` exporta CSV UTF-8 con BOM y neutralización de inyección de fórmulas (`=`, `+`, `-`, `@`, `\t`, `\r`).
3. **`pos` (Punto de venta y sucursales):**
   - `GET /sucursales` lista las 3 sedes; `POST /ventas` agrupa ítems para evitar interbloqueos, exige productos activos, descuenta inventario atómicamente, toma `precio` y `costo` directamente del catálogo e inserta venta y detalle en una única transacción.
   - `GET /ventas` y `GET /ventas/{id}` permiten filtrar historial por fecha, sucursal y cliente; `GET /reportes/ventas-sucursal` exporta el resumen por sucursal en CSV.
4. **`crm` (Clientes):**
   - `/clientes` soporta alta (validando unicidad de `documento` con respuesta `409 Conflict` ante duplicados) y consulta por documento; `GET /clientes/{id}/compras` expone el historial de compras desde `pos` manteniendo dependencia unidireccional `pos → crm`.
5. **`dashboard` (Analítica de solo lectura):**
   - `GET /dashboard/kpis` y los tres endpoints de series (`/graficos/ventas-sucursal`, `/graficos/ventas-diarias`, `/graficos/top-productos`) operan mediante consultas SQL parametrizadas sobre `NamedParameterJdbcTemplate` sin modificar datos.
6. **`ai` (Inteligencia artificial):**
   - Agrupado en `LlmClient` (resiliente), `AiTraceService`, `CommercialAgentService`, `InventoryAgentService`, `InventoryOrderApprovalService` y `ChatbotService`, exponiendo los endpoints bajo `/ia/**`.

---

## 10. Chatbot gerencial y batería de verificación (`RF-16`, `F4-07`, `F5-04`)

El chatbot (`POST /ia/chatbot/preguntar` y `GET /ia/chatbot/historial`) conecta el lenguaje natural con **6 herramientas deterministas de solo lectura** sobre los servicios del ERP:

1. `productosMasVendidos` (`DashboardService.getTopProducts`)
2. `riesgoAgotamiento` (`InventoryService.listCritical`)
3. `sucursalMenoresVentas` (`DashboardService.getSalesByBranch`)
4. `proveedoresPedidosPendientes` (`PurchaseOrderService.list(PENDIENTE)`)
5. `consultarKpis` (`DashboardService.getKpis`)
6. `productosBajaRotacion` (`DashboardService.getLowTurnoverProducts`)

### Mecanismo de coherencia y "sin información"
- Cuando la API del LLM está activa, recibe el esquema JSON de las 6 herramientas (*function calling*) y redacta únicamente a partir de las cifras devueltas por el backend.
- Si el LLM falla por timeout, cuota o ausencia de `LLM_API_KEY`, el sistema activa automáticamente el **respaldo determinista** (`F4-09`), mapeando la intención normalizada en español a las herramientas correspondientes.
- Si la pregunta está fuera del alcance de SuperAndes (p. ej. clima o deportes) o los filtros no arrojan registros, el chatbot **no inventa cifras**, asigna `hasEnoughInformation = false` y devuelve un aviso explícito indicando las consultas soportadas.
- Todas las preguntas, respuestas y herramientas ejecutadas quedan guardadas en `chat_log`. Los resultados completos de la batería de **10 preguntas** (8 de negocio y 2 fuera de alcance) se encuentran registrados en [pruebas_chatbot.md](pruebas_chatbot.md).

---

## 11. Indicadores clave de desempeño (KPI) y verificación contra semilla

Todos los KPI se calculan en [DashboardService.java](../backend/src/main/java/co/superandes/dashboard/service/DashboardService.java) y [DashboardRepository.java](../backend/src/main/java/co/superandes/dashboard/repository/DashboardRepository.java), devuelven metadatos completos para el tooltip del frontend e incluyen verificación automatizada contra la semilla `V2` en [DashboardSeedKpiTest.java](../backend/src/test/java/co/superandes/DashboardSeedKpiTest.java):

| # | KPI (clave API) | Definición | Fórmula | Periodo | Fuente | Valor semilla (30 días) | Valor semilla (60 días) |
|---|---|---|---|---|---|---|---|
| 1 | **Ventas totales** (`VENTAS_TOTALES`) | Suma monetaria de las ventas del periodo | $\sum \text{venta.total}$ | Filtro `desde`–`hasta` (def. 30d) | `venta` | `7987500.00 COP` | `13198000.00 COP` |
| 2 | **Ticket promedio** (`TICKET_PROMEDIO`) | Ingreso medio por transacción | $\text{Ventas totales} / \text{N.º ventas}$ | Filtro `desde`–`hasta` | `venta` | `38035.71 COP` | `32995.00 COP` |
| 3 | **Margen bruto %** (`MARGEN_BRUTO`) | Rentabilidad bruta sobre precio y costo históricos | $(\text{Ventas} - \sum \text{cant.} \times \text{costo\_u}) / \text{Ventas} \times 100$ | Filtro `desde`–`hasta` | `detalle_venta`, `producto` | `30.46 %` | `30.54 %` |
| 4 | **Nivel de agotamiento %** (`NIVEL_AGOTAMIENTO`) | Proporción de productos activos con stock 0 en alguna sucursal | $\text{Productos con stock}=0 / \text{Activos} \times 100$ | Estado actual | `inventario`, `producto` | `15.00 %` | `15.00 %` |
| 5 | **Baja rotación** (`BAJA_ROTACION`) | Productos activos con ventas menores a 5 unidades en 30 días | $\text{Activos con } \sum \text{cant.\_30d} < 5$ | Últimos 30 días | `detalle_venta`, `producto` | `6 productos` | `6 productos` |
| 6 | **Cumplimiento de pedidos %** (`CUMPLIMIENTO_PEDIDOS`) | Pedidos recibidos en o antes de la fecha prometida | $\text{A tiempo} / \text{Programados} \times 100$ | Filtro `desde`–`hasta` | `pedido_compra` | `60.00 %` (`3/5`) | `66.67 %` (`4/6`) |
| 7 | **Clientes recurrentes** (`CLIENTES_RECURRENTES`) | Clientes identificados con más de una compra | $\text{COUNT}(\text{cliente\_id}: \text{compras} > 1)$ | Filtro `desde`–`hasta` | `venta` | `25 clientes` | `25 clientes` |
| 8 | **Rotación de inventario** (`ROTACION_INVENTARIO`) | Veces que el inventario valorizado actual cubre el costo vendido | $\text{Costo de ventas} / \text{Valor inventario actual}$ | Filtro `desde`–`hasta` | `detalle_venta`, `inventario` | `0.16 veces` | `0.27 veces` |

*(Gráficos complementarios: ventas por sucursal, ventas diarias UTC —59 días en semilla— y Top 10 productos por ingreso).*

---

## 14. Uso de Inteligencia Artificial en el sistema y en el desarrollo

### 14.1 Uso en el producto (arquitectura multiagente y gobernanza)
1. **Agente Comercial (`POST /ia/agentes/comercial/analizar`):** analiza ventas por sede, top productos, productos de baja rotación y clasifica tendencias por producto comparando la mitad reciente vs. la mitad anterior (`CRECIENTE` si $\ge +15\%$, `DECRECIENTE` si $\le -15\%$, `ESTABLE`, `SIN_DATOS`).
2. **Agente de Inventario (`POST /ia/agentes/inventario/analizar`):** detecta los ítems críticos (`stock = 0` o `< stock_minimo`), calcula cobertura estimada en días ($\text{stock} / \text{venta diaria promedio}$) para priorizar urgencia (`CRITICA`, `ALTA`, `MEDIA`), e **interactúa internamente** con el Agente Comercial consultando la tendencia de cada producto crítico para ajustar la cantidad sugerida (`+25%` en tendencia creciente y `-25%` en decreciente).
3. **Trazabilidad y control humano:** cada llamada interna `CONSULTAR_TENDENCIA_COMERCIAL` y cada ejecución quedan registradas en `agent_log` (`GET /ia/agentes/logs`). Ningún agente modifica inventario ni crea órdenes por su cuenta: la creación del pedido ocurre únicamente cuando un usuario `ADMIN` o `GERENTE` invoca `POST /ia/agentes/inventario/aprobar-pedido`.
4. **Resiliencia y transparencia:** las llamadas al LLM usan timeout configurable (`8000 ms` por defecto), caché TTL en memoria (`300 s`) y nunca se ejecutan dentro de bucles. Toda salida incluye `aiGenerated = true` y `disclaimer = "Generado por IA – requiere validación humana"`.

### 14.2 Uso de IA durante el desarrollo
Durante la construcción del backend se utilizó asistencia de IA generativa documentada sesión a sesión en [prompts.md](prompts.md), aplicando validación crítica sobre cada salida generada (se corrigieron detalles de concurrencia con bloqueos pesimistas, orden determinista de productos en Flyway `V2`, fallos de concatenación SQL en *text blocks* y manejo uniforme de rutas 404/405).

---

## 15. Seguridad, pruebas y limitaciones

### 15.1 Controles de seguridad y verificación
- **Auditoría completa (`F5-05`):** documentada en [revision_seguridad.md](revision_seguridad.md). Se verificó que no existen archivos `.env` ni credenciales reales en el historial Git, que CORS prohíbe `*`, que todas las rutas protegidas validan JWT, que las mutaciones exigen `@PreAuthorize` acorde al rol y que todas las consultas usan parámetros enlazados.
- **Cobertura de pruebas automatizadas:** `.\mvnw.cmd test -B` ejecutado sobre PostgreSQL 16 (con las variables locales de base de datos y `JWT_SECRET` activas) obtuvo **128 pruebas exitosas (`0` fallos, `0` errores, `0` omitidas)** abarcando pruebas unitarias, seguridad/JWT, reglas de negocio transaccionales, cliente LLM con `MockRestServiceServer`, batería del chatbot y verificación SQL de los 8 KPIs contra `V2`.

### 15.2 Limitaciones conocidas y trabajo futuro
1. **Capa gratuita en nube:** Render Free suspende el servicio tras inactividad (~15 min de *cold start*), por lo que requiere despertado previo o monitoreo periódico (`/health`), y la JVM se acota a `-Xmx350m`.
2. **Enrutamiento de respaldo del chatbot:** en ausencia de proveedor LLM activo, el chatbot utiliza detección determinista de intención por palabras clave en español, lo que cubre las consultas de negocio previstas pero tiene menor flexibilidad ante redacciones muy ambiguas que un modelo con *function calling* activo.
3. **Consultas del Agente de Inventario:** la evaluación de tendencia por par `(producto, sucursal)` ejecuta una consulta parametrizada por ítem crítico (`26` ítems en la semilla `V2`); ante catálogos de miles de referencias conviene optimizarla con una única consulta en lote.
4. **Alcance del MVP:** quedan fuera del alcance actual devoluciones, facturación electrónica, múltiples monedas, recuperación de contraseña por correo y segmentación avanzada de clientes, que podrían incorporarse en iteraciones posteriores sobre esta arquitectura modular.
