# Registro de prompts (SuperAndes)

## [F0-01 / F0-05] Modelado de datos y migración Flyway V1 (2026-11-28)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Diseñar e implementar el modelado de datos del MVP añadiendo `roles` y `usuario_roles` para Spring Security, `cliente.email` obligatorio, unificando el paquete base a `co.superandes`, documentando el modelo en `/docs` y creando la migración Flyway `V1` con sus entidades JPA.
- Qué generó:
  - Documento [modelo_datos.md](modelo_datos.md) con diagrama ER y diccionario de 15 tablas.
  - Migración [V1__init_schema.sql](../backend/src/main/resources/db/migration/V1__init_schema.sql) con restricciones `CHECK`, `UNIQUE`, claves foráneas, índices y semilla de roles fijos (`ADMIN`, `GERENTE`).
  - Renombramiento de `com.SuperAndes.backend` a `co.superandes`, configuración de `spring.jpa.hibernate.ddl-auto=validate` y `DB_URL`/`DB_USER`/`DB_PASSWORD` en `application.properties`, 14 entidades JPA y 2 enums distribuidos en `shared`, `pos`, `scm`, `crm` y `ai`, más pruebas unitarias de mapeo en `DomainModelMappingTest`.
- Qué se corrigió o rechazó, y por qué:
  - Se reemplazó el rol como columna única en `usuario` por las tablas `roles` y `usuario_roles` manteniendo únicamente `ADMIN` y `GERENTE`.
  - Se añadió `usuario_id` en `pedido_compra` para cumplir la auditoría de `F2-04`, que no aparecía en el resumen preliminar de `MVP.md`.
  - Las referencias entre módulos distintos se dejaron como `FOREIGN KEY` en SQL y como campos `Long` en JPA para respetar el aislamiento modular de `AGENTS.md`.

## [F0-01 / F0-03] Contrato de endpoints, `/health`, OpenAPI y seguridad base (2026-11-28)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Completar `F0-01` con la lista preliminar de endpoints por módulo y avanzar con `F0-03` implementando `/health`, configuración de Swagger/OpenAPI y `SecurityFilterChain` base.
- Qué generó:
  - Documento [endpoints.md](endpoints.md) con las rutas, roles y criterios de error/IA por módulo (`shared`, `scm`, `pos`, `crm`, `dashboard`, `ai`).
  - `dashboard/package-info.java`, [HealthResponse.java](../backend/src/main/java/co/superandes/shared/dto/HealthResponse.java), [HealthController.java](../backend/src/main/java/co/superandes/shared/controller/HealthController.java), [OpenApiConfig.java](../backend/src/main/java/co/superandes/shared/config/OpenApiConfig.java), [SecurityConfig.java](../backend/src/main/java/co/superandes/shared/config/SecurityConfig.java) y [HealthAndSecurityTest.java](../backend/src/test/java/co/superandes/HealthAndSecurityTest.java).
- Qué se corrigió o rechazó, y por qué:
  - En `SecurityConfig` se bloquea explícitamente `*` o valores vacíos en `app.cors.allowed-origins` y se responde `401` en endpoints no públicos mediante `HttpStatusEntryPoint`, sin habilitar todavía rutas privadas hasta implementar JWT en `F1-01`.

## [F0-06] Migración Flyway V2 con datos semilla coherentes (2026-11-28)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Implementar la migración `V2__seed_data.sql` con datos 100 % ficticios y verificables para pruebas de KPIs, agentes y chatbot.
- Qué generó:
  - Archivo [V2__seed_data.sql](../backend/src/main/resources/db/migration/V2__seed_data.sql) con 2 usuarios (`ADMIN` y `GERENTE` con hashes BCrypt reales), 3 sucursales, 5 proveedores, 40 productos en 5 categorías, 120 registros de inventario (incluyendo agotados y bajo mínimo), 30 clientes, 3 ajustes de inventario, 10 pedidos de compra (a tiempo, tardíos, aprobados y pendientes) y 400 ventas en los últimos 59 días con detalle calculado y baja rotación controlada.
- Qué se corrigió o rechazó, y por qué:
  - Las fechas de ventas se calcularon relativas a `NOW()` con al menos 1 hora en el pasado para evitar registros futuros según la zona horaria, y `venta.total` se recalculó desde `detalle_venta` para garantizar exactitud matemática en los KPIs.

## [F0-07 / F1-02 / F1-01] Render Dockerfile, ControllerAdvice global y autenticación JWT (2026-11-28)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Cerrar `F0-07` (`-Xmx350m` y `PORT`), implementar `F1-02` (`@RestControllerAdvice` uniforme) e implementar `F1-01` (autenticación JWT con `jjwt 0.13.0`, BCrypt y roles `ADMIN`/`GERENTE`).
- Qué generó:
  - `F0-07`: ajuste de `JAVA_OPTS` por defecto a `-Xmx350m` en [Dockerfile](../backend/Dockerfile) y `server.port=${PORT:8080}` en [application.properties](../backend/src/main/resources/application.properties).
  - `F1-02`: [ApiErrorResponse.java](../backend/src/main/java/co/superandes/shared/dto/ApiErrorResponse.java), excepciones de negocio (`ResourceNotFoundException`, `BusinessRuleException`, `ConflictException`), [GlobalExceptionHandler.java](../backend/src/main/java/co/superandes/shared/exception/GlobalExceptionHandler.java) y [GlobalExceptionHandlerTest.java](../backend/src/test/java/co/superandes/GlobalExceptionHandlerTest.java).
  - `F1-01`: dependencias `jjwt` (`0.13.0`) en [pom.xml](../backend/pom.xml), [UserRepository.java](../backend/src/main/java/co/superandes/shared/repository/UserRepository.java), [UserPrincipal.java](../backend/src/main/java/co/superandes/shared/service/UserPrincipal.java), [CustomUserDetailsService.java](../backend/src/main/java/co/superandes/shared/service/CustomUserDetailsService.java), [JwtService.java](../backend/src/main/java/co/superandes/shared/service/JwtService.java), [JwtAuthenticationFilter.java](../backend/src/main/java/co/superandes/shared/config/JwtAuthenticationFilter.java), [AuthService.java](../backend/src/main/java/co/superandes/shared/service/AuthService.java), [AuthController.java](../backend/src/main/java/co/superandes/shared/controller/AuthController.java), DTOs `LoginRequest`/`LoginResponse`, actualización de [SecurityConfig.java](../backend/src/main/java/co/superandes/shared/config/SecurityConfig.java) y pruebas [AuthAndJwtTest.java](../backend/src/test/java/co/superandes/AuthAndJwtTest.java).
- Qué se corrigió o rechazó, y por qué:
  - `JwtAuthenticationFilter` excluye rutas públicas (`/auth/login`, `/health`, Swagger) para evitar que un token vencido enviado por el cliente bloquee un nuevo login, y delega errores `401`/`403` de Security al `HandlerExceptionResolver` para garantizar el mismo JSON uniforme de `GlobalExceptionHandler`.

## [F1-03] SCM: CRUD de proveedores con baja lógica (2026-11-28)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Implementar el CRUD de proveedores en el módulo `scm` con baja lógica (`activo = false`), validaciones DTO, seguridad por rol (`ADMIN` para escritura) y pruebas unitarias/MockMvc.
- Qué generó:
  - [SupplierRepository.java](../backend/src/main/java/co/superandes/scm/repository/SupplierRepository.java), [SupplierRequest.java](../backend/src/main/java/co/superandes/scm/dto/SupplierRequest.java), [SupplierResponse.java](../backend/src/main/java/co/superandes/scm/dto/SupplierResponse.java), [SupplierService.java](../backend/src/main/java/co/superandes/scm/service/SupplierService.java) y [SupplierController.java](../backend/src/main/java/co/superandes/scm/controller/SupplierController.java).
  - Pruebas [SupplierServiceTest.java](../backend/src/test/java/co/superandes/SupplierServiceTest.java) y [SupplierControllerTest.java](../backend/src/test/java/co/superandes/SupplierControllerTest.java).
- Qué se corrigió o rechazó, y por qué:
  - No se agregó unicidad por nombre en `proveedor` porque el esquema `V1` y la especificación del MVP no la exigen; se aplicó recorte de espacios (`trim`) y límites `@Size` alineados con las columnas `VARCHAR(150)` / `VARCHAR(200)`.

## [F1-04] SCM: CRUD de productos con baja lógica y validaciones (2026-11-28)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Implementar el CRUD de productos en el módulo `scm` con filtros (`categoria`, `proveedorId`, `activo`), baja lógica (`activo = false`), validación de costos/precios no negativos, proveedor activo y pruebas unitarias/MockMvc.
- Qué generó:
  - [ProductRepository.java](../backend/src/main/java/co/superandes/scm/repository/ProductRepository.java), [ProductRequest.java](../backend/src/main/java/co/superandes/scm/dto/ProductRequest.java), [ProductResponse.java](../backend/src/main/java/co/superandes/scm/dto/ProductResponse.java), [ProductService.java](../backend/src/main/java/co/superandes/scm/service/ProductService.java) y [ProductController.java](../backend/src/main/java/co/superandes/scm/controller/ProductController.java).
  - Pruebas [ProductServiceTest.java](../backend/src/test/java/co/superandes/ProductServiceTest.java) y [ProductControllerTest.java](../backend/src/test/java/co/superandes/ProductControllerTest.java).
- Qué se corrigió o rechazó, y por qué:
  - Se usó `JpaSpecificationExecutor` con `fetch("supplier")` para evitar errores de inferencia de parámetros `null` en PostgreSQL y consultas N+1 al listar con `open-in-view=false`.

## [F1-05] SCM: consulta de inventario y ajuste manual sin stock negativo (2026-11-28)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Implementar la consulta de inventario y el ajuste manual con motivo en `scm`, respetando el aislamiento con `pos` (`BranchService`) y garantizando stock no negativo de forma atómica.
- Qué generó:
  - En `pos`: [BranchRepository.java](../backend/src/main/java/co/superandes/pos/repository/BranchRepository.java), [BranchResponse.java](../backend/src/main/java/co/superandes/pos/dto/BranchResponse.java), [BranchService.java](../backend/src/main/java/co/superandes/pos/service/BranchService.java), [BranchController.java](../backend/src/main/java/co/superandes/pos/controller/BranchController.java) (`GET /sucursales`).
  - En `scm`: [InventoryRepository.java](../backend/src/main/java/co/superandes/scm/repository/InventoryRepository.java), [InventoryAdjustmentRepository.java](../backend/src/main/java/co/superandes/scm/repository/InventoryAdjustmentRepository.java), DTOs `InventoryResponse`, `InventoryAdjustmentRequest`, `InventoryAdjustmentResponse`, [InventoryService.java](../backend/src/main/java/co/superandes/scm/service/InventoryService.java) e [InventoryController.java](../backend/src/main/java/co/superandes/scm/controller/InventoryController.java).
  - Pruebas [BranchServiceAndControllerTest.java](../backend/src/test/java/co/superandes/BranchServiceAndControllerTest.java), [InventoryServiceTest.java](../backend/src/test/java/co/superandes/InventoryServiceTest.java) e [InventoryControllerTest.java](../backend/src/test/java/co/superandes/InventoryControllerTest.java).
- Qué se corrigió o rechazó, y por qué:
  - `scm` consulta sucursales mediante `BranchService` en lugar de acceder a `BranchRepository`, manteniendo los límites modulares de `AGENTS.md`, y realiza la actualización con `UPDATE ... WHERE (cantidad + :delta) >= 0` para evitar condiciones de carrera y reutilizar `decreaseStock`/`increaseStock` en Fase 2.

## [F1-06] CRM: crear y consultar clientes con documento único (2026-11-28)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Implementar el módulo `crm` para crear y consultar clientes validando documento único, correo obligatorio y respuestas uniformes ante duplicados.
- Qué generó:
  - [CustomerRepository.java](../backend/src/main/java/co/superandes/crm/repository/CustomerRepository.java), [CustomerRequest.java](../backend/src/main/java/co/superandes/crm/dto/CustomerRequest.java), [CustomerResponse.java](../backend/src/main/java/co/superandes/crm/dto/CustomerResponse.java), [CustomerService.java](../backend/src/main/java/co/superandes/crm/service/CustomerService.java) y [CustomerController.java](../backend/src/main/java/co/superandes/crm/controller/CustomerController.java).
  - Pruebas [CustomerServiceTest.java](../backend/src/test/java/co/superandes/CustomerServiceTest.java) y [CustomerControllerTest.java](../backend/src/test/java/co/superandes/CustomerControllerTest.java).
- Qué se corrigió o rechazó, y por qué:
  - El historial de compras (`GET /clientes/{id}/compras`) se difiere a `F2-01`/`F2-02` porque depende del servicio de ventas del módulo `pos`, evitando dependencias circulares o stubs vacíos.

## [F2-01] POS: registro transaccional de ventas (`POST /ventas`) (2026-11-28)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Implementar `POST /ventas` transaccional en el módulo `pos` validando stock, tomando precio/costo desde `ProductService`, descontando inventario atómicamente mediante `InventoryService` y calculando el total en backend.
- Qué generó:
  - [SaleRepository.java](../backend/src/main/java/co/superandes/pos/repository/SaleRepository.java), DTOs (`SaleItemRequest`, `SaleRequest`, `SaleItemResponse`, `SaleResponse`), [SaleService.java](../backend/src/main/java/co/superandes/pos/service/SaleService.java) y [SaleController.java](../backend/src/main/java/co/superandes/pos/controller/SaleController.java).
  - Pruebas [SaleServiceTest.java](../backend/src/test/java/co/superandes/SaleServiceTest.java) y [SaleControllerTest.java](../backend/src/test/java/co/superandes/SaleControllerTest.java).
- Qué se corrigió o rechazó, y por qué:
  - Los ítems repetidos del carrito se agrupan y ordenan por `productId` en un `TreeMap` antes de descontar inventario para evitar interbloqueos ante ventas concurrentes y asegurar que los precios provengan únicamente del catálogo.

## [F2-02] POS: historial y detalle de ventas + compras por cliente (2026-11-28)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Implementar historial de ventas con filtros por fecha, sucursal y cliente, detalle de venta y el historial de compras de cliente (`GET /clientes/{id}/compras`).
- Qué generó:
  - Helpers batch `mapNamesByIds` en `CustomerService` y `ProductService` para evitar consultas N+1.
  - [SaleSummaryResponse.java](../backend/src/main/java/co/superandes/pos/dto/SaleSummaryResponse.java), métodos `list`, `getById` y `listByCustomer` en [SaleService.java](../backend/src/main/java/co/superandes/pos/service/SaleService.java), endpoints `GET /ventas` y `GET /ventas/{id}` en [SaleController.java](../backend/src/main/java/co/superandes/pos/controller/SaleController.java) y [CustomerPurchasesController.java](../backend/src/main/java/co/superandes/pos/controller/CustomerPurchasesController.java) (`GET /clientes/{id}/compras`).
  - Ampliación de pruebas en [SaleServiceTest.java](../backend/src/test/java/co/superandes/SaleServiceTest.java) y [SaleControllerTest.java](../backend/src/test/java/co/superandes/SaleControllerTest.java).
- Qué se corrigió o rechazó, y por qué:
  - `GET /clientes/{id}/compras` se ubicó en `pos` (`CustomerPurchasesController`) en lugar de `crm` para mantener unidireccional la dependencia `pos → crm` sin generar un ciclo entre módulos.

## [F2-03 / F2-04] SCM: pedidos de compra y control de transiciones (2026-11-28)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Implementar gestión de pedidos de compra (`PENDIENTE → APROBADO → RECIBIDO / CANCELADO`), bloqueo ante transiciones inválidas, incremento de inventario al recibir y auditoría de usuario y fechas.
- Qué generó:
  - [PurchaseOrderRepository.java](../backend/src/main/java/co/superandes/scm/repository/PurchaseOrderRepository.java), DTOs (`PurchaseOrderItemRequest`, `PurchaseOrderRequest`, `PurchaseOrderItemResponse`, `PurchaseOrderResponse`), [PurchaseOrderService.java](../backend/src/main/java/co/superandes/scm/service/PurchaseOrderService.java) y [PurchaseOrderController.java](../backend/src/main/java/co/superandes/scm/controller/PurchaseOrderController.java).
  - Pruebas [PurchaseOrderServiceTest.java](../backend/src/test/java/co/superandes/PurchaseOrderServiceTest.java) y [PurchaseOrderControllerTest.java](../backend/src/test/java/co/superandes/PurchaseOrderControllerTest.java).
- Qué se corrigió o rechazó, y por qué:
  - Las transiciones de estado utilizan `LockModeType.PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE` sin `LEFT JOIN`) para impedir doble incremento de inventario ante recepciones concurrentes en PostgreSQL.

## [F3-01 a F3-04] Dashboard gerencial: 8 KPIs y 3 gráficos (2026-11-28)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Implementar el módulo `dashboard` de solo lectura con los 8 KPIs del MVP (valor, definición, fórmula, periodo, fuente e interpretación) y los 3 gráficos filtrables por fechas, sucursal y categoría.
- Qué generó:
  - DTOs en `dashboard/dto/`: `KpiMetricResponse`, `DashboardKpisResponse`, `BranchSalesPoint`, `DailySalesPoint`, `TopProductPoint`.
  - [DashboardRepository.java](../backend/src/main/java/co/superandes/dashboard/repository/DashboardRepository.java) con SQL parametrizado mediante `NamedParameterJdbcTemplate`, [DashboardService.java](../backend/src/main/java/co/superandes/dashboard/service/DashboardService.java) y [DashboardController.java](../backend/src/main/java/co/superandes/dashboard/controller/DashboardController.java).
  - Pruebas [DashboardServiceTest.java](../backend/src/test/java/co/superandes/DashboardServiceTest.java) y [DashboardControllerTest.java](../backend/src/test/java/co/superandes/DashboardControllerTest.java).
- Qué se corrigió o rechazó, y por qué:
  - Se usó CTE `sales_30d` para el KPI de baja rotación en lugar de filtrar `venta` directamente sobre el `LEFT JOIN` (lo que habría incluido ventas de otras sucursales al filtrar por `sucursalId`), y se añadió `@Autowired` al constructor principal de `DashboardService` por tener constructor auxiliar con `Clock` para pruebas.

## [F3-06] Reportes CSV de inventario crítico y ventas por sucursal (2026-11-28)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Implementar exportación CSV en UTF-8 con BOM para hoja de cálculo de inventario crítico (`/reportes/inventario-critico`) y ventas por sucursal (`/reportes/ventas-sucursal`).
- Qué generó:
  - [CsvExportUtil.java](../backend/src/main/java/co/superandes/shared/util/CsvExportUtil.java) con escape de comillas/comas, BOM UTF-8 y neutralización de inyección de fórmulas.
  - Exportación en [InventoryService.java](../backend/src/main/java/co/superandes/scm/service/InventoryService.java) y [ScmReportController.java](../backend/src/main/java/co/superandes/scm/controller/ScmReportController.java).
  - Exportación en [SaleService.java](../backend/src/main/java/co/superandes/pos/service/SaleService.java) y [PosReportController.java](../backend/src/main/java/co/superandes/pos/controller/PosReportController.java).
  - Pruebas [ReportExportTest.java](../backend/src/test/java/co/superandes/ReportExportTest.java).
- Qué se corrigió o rechazó, y por qué:
  - Se extrajo `findSales` en `SaleService` para evitar consultas innecesarias a `CustomerService` al generar el agregado por sucursal, e incluir sucursales sin ventas con conteo y total en cero.

## [F0-06 / F3-05] Correcciones tras pruebas en Docker y pruebas KPI contra semilla (2026-11-29)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Validar la pila completa con `docker compose up --build`, resolver los hallazgos detectados (env vars en Compose, rutas 404/405 uniformes y orden determinista en `V2__seed_data.sql`) y agregar pruebas JUnit de los 8 KPIs contra los datos semilla (`F3-05`).
- Qué generó:
  - Actualización de [compose.yaml](../backend/compose.yaml), [.env.example](../backend/.env.example), [GlobalExceptionHandler.java](../backend/src/main/java/co/superandes/shared/exception/GlobalExceptionHandler.java), [GlobalExceptionHandlerTest.java](../backend/src/test/java/co/superandes/GlobalExceptionHandlerTest.java) y [V2__seed_data.sql](../backend/src/main/resources/db/migration/V2__seed_data.sql).
  - Pruebas de integración [DashboardSeedKpiTest.java](../backend/src/test/java/co/superandes/DashboardSeedKpiTest.java) verificando los 8 KPIs (ventana 30d, 60d, filtro por sucursal y categoría) y los 3 gráficos contra PostgreSQL.
- Qué se corrigió o rechazó, y por qué:
  - `INSERT INTO producto` en `V2` carecía de `ORDER BY`, por lo que `JOIN proveedor` desordenaba los `id` respecto a los arreglos `v_trending_up`/`v_low_idx`; además, `(i % 10) <> 0` omitía el 10.º elemento de `v_trending_up` en días recientes. Se agregó columna `seq` + `ORDER BY`, cursores secuenciales y anclaje UTC en `make_interval(secs => i)`.

## [F4-01 / F4-02] Cliente LLM resiliente y trazabilidad IA (2026-11-29)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Implementar el cliente LLM configurable con timeouts, caché TTL y respaldo ante fallos (`F4-01`), junto con los repositorios, servicios y endpoints de consulta para `agent_log` y `chat_log` (`F4-02`).
- Qué generó:
  - Cliente [LlmClient.java](../backend/src/main/java/co/superandes/ai/client/LlmClient.java) y DTOs (`LlmMessage`, `LlmToolDefinition`, `LlmToolCall`, `LlmCompletionResult`), más configuración en [application.properties](../backend/src/main/resources/application.properties).
  - Repositorios [AgentLogRepository.java](../backend/src/main/java/co/superandes/ai/repository/AgentLogRepository.java) y [ChatLogRepository.java](../backend/src/main/java/co/superandes/ai/repository/ChatLogRepository.java), DTOs (`AgentLogResponse`, `ChatLogResponse`, `AiConstants`), [AiTraceService.java](../backend/src/main/java/co/superandes/ai/service/AiTraceService.java) y [AiTraceController.java](../backend/src/main/java/co/superandes/ai/controller/AiTraceController.java).
  - Pruebas [LlmClientTest.java](../backend/src/test/java/co/superandes/LlmClientTest.java), [AiTraceServiceTest.java](../backend/src/test/java/co/superandes/AiTraceServiceTest.java) y [AiTraceControllerTest.java](../backend/src/test/java/co/superandes/AiTraceControllerTest.java).
- Qué se corrigió o rechazó, y por qué:
  - Se usó `RestClient` con `JdkClientHttpRequestFactory` ya incluido en Spring Boot en lugar de añadir librerías externas al `pom.xml`, conservando `@Autowired` en el constructor de producción y un constructor separado con `RestClient.Builder` + `Clock` para pruebas con `MockRestServiceServer`.

## [F4-03 a F4-05] Agente Comercial, Agente de Inventario e interacción entre agentes (2026-11-29)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Implementar el Agente Comercial (`POST /ia/agentes/comercial/analizar`), el Agente de Inventario (`POST /ia/agentes/inventario/analizar`) y la interacción entre ambos (`agent_log`) con consultas deterministas y respaldo sin LLM.
- Qué generó:
  - Consultas deterministas de solo lectura en [DashboardRepository.java](../backend/src/main/java/co/superandes/dashboard/repository/DashboardRepository.java), [DashboardService.java](../backend/src/main/java/co/superandes/dashboard/service/DashboardService.java) (`getProductTrends`, `getLowTurnoverProducts`, `getProductSales`) e [InventoryService.java](../backend/src/main/java/co/superandes/scm/service/InventoryService.java) (`listCritical`).
  - [CommercialAgentService.java](../backend/src/main/java/co/superandes/ai/service/CommercialAgentService.java), [CommercialAgentController.java](../backend/src/main/java/co/superandes/ai/controller/CommercialAgentController.java), [InventoryAgentService.java](../backend/src/main/java/co/superandes/ai/service/InventoryAgentService.java) y [InventoryAgentController.java](../backend/src/main/java/co/superandes/ai/controller/InventoryAgentController.java).
  - Pruebas [DashboardServiceTest.java](../backend/src/test/java/co/superandes/DashboardServiceTest.java), [CommercialAgentServiceTest.java](../backend/src/test/java/co/superandes/CommercialAgentServiceTest.java), [CommercialAgentControllerTest.java](../backend/src/test/java/co/superandes/CommercialAgentControllerTest.java), [InventoryAgentServiceTest.java](../backend/src/test/java/co/superandes/InventoryAgentServiceTest.java) e [InventoryAgentControllerTest.java](../backend/src/test/java/co/superandes/InventoryAgentControllerTest.java).
- Qué se corrigió o rechazó, y por qué:
  - El módulo `ai` consume exclusivamente servicios públicos (`DashboardService`, `InventoryService`, `ProductService`, `SupplierService`, `CommercialAgentService`) sin inyectar repositorios ni entidades de otros módulos, y realiza como máximo una llamada al LLM fuera de bucles manteniendo el umbral de baja rotación explícito (`5`).

## [F4-06 a F4-10] Aprobación humana de pedidos y chatbot gerencial (2026-11-29)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Implementar la aprobación humana que convierte recomendaciones en pedidos de compra (`POST /ia/agentes/inventario/aprobar-pedido`), el chatbot en lenguaje natural con *function calling* y manejo explícito de "sin información" (`POST /ia/chatbot/preguntar`), la etiqueta IA en todas las salidas y el respaldo determinista completo.
- Qué generó:
  - [InventoryOrderApprovalService.java](../backend/src/main/java/co/superandes/ai/service/InventoryOrderApprovalService.java), DTOs (`ApproveInventoryOrderRequest`, `ApproveInventoryOrderResponse`) y endpoint en [InventoryAgentController.java](../backend/src/main/java/co/superandes/ai/controller/InventoryAgentController.java).
  - [ChatbotService.java](../backend/src/main/java/co/superandes/ai/service/ChatbotService.java), DTOs (`ChatbotQuestionRequest`, `ChatbotAnswerResponse`) y [ChatbotController.java](../backend/src/main/java/co/superandes/ai/controller/ChatbotController.java).
  - Pruebas [InventoryOrderApprovalServiceTest.java](../backend/src/test/java/co/superandes/InventoryOrderApprovalServiceTest.java), [InventoryAgentControllerTest.java](../backend/src/test/java/co/superandes/InventoryAgentControllerTest.java), [ChatbotServiceTest.java](../backend/src/test/java/co/superandes/ChatbotServiceTest.java) y [ChatbotControllerTest.java](../backend/src/test/java/co/superandes/ChatbotControllerTest.java).
- Qué se corrigió o rechazó, y por qué:
  - La aprobación humana se separó en `InventoryOrderApprovalService` delegando exclusivamente en `PurchaseOrderService.create` (para que la IA nunca cree pedidos autónomamente), y el chatbot ejecuta sus 6 herramientas sobre servicios públicos reales con respaldo determinista si falla el LLM o si la consulta cae fuera del dominio ERP.

## [F5-03 a F6-02] Integración IA, batería chatbot, seguridad y README (2026-11-29)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Cerrar la parte técnica del backend ejecutando pruebas de integración contra la semilla V2 (`F5-03`), la batería de 10 preguntas del chatbot (`F5-04`), la auditoría de seguridad e historial git (`F5-05`) y la documentación de instalación y despliegue (`F6-01` y `F6-02`).
- Qué generó:
  - Pruebas integradas [AiSeedIntegrationTest.java](../backend/src/test/java/co/superandes/AiSeedIntegrationTest.java) con rollback transaccional sobre PostgreSQL V2.
  - Evidencia de batería de 10 preguntas del chatbot (8 con datos reales y 2 fuera de alcance) en [pruebas_chatbot.md](pruebas_chatbot.md).
  - Informe de revisión de seguridad e historial git en [revision_seguridad.md](revision_seguridad.md).
  - Guía completa de instalación, variables de entorno, Docker, pruebas y despliegue en [README.md](../README.md).
- Qué se corrigió o rechazó, y por qué:
  - En `AiSeedIntegrationTest` se fijó `app.ai.llm.api-key=` mediante `@TestPropertySource` para que la suite automática no realice peticiones HTTP externas contra proveedores LLM si existe una clave de prueba en `.env`, manteniendo ejecución determinista sin conexión.

## [F6-03 / F6-04] Redacción de secciones técnicas del informe final (2026-11-29)
- Herramienta/modelo: Antigravity (Gemini)
- Prompt (resumen o texto): Redactar la parte correspondiente del informe final académico (`F6-03`: secciones 1 a 8; `F6-04`: secciones 9, 10, 11, 14 y 15) usando únicamente datos, código, KPIs y evidencias verificadas del repositorio.
- Qué generó:
  - Documento [informe_parte_jose.md](informe_parte_jose.md) con portada, resumen ejecutivo, problema, justificación, objetivos, requerimientos funcionales/no funcionales (`RF-01` a `RF-17`), stack tecnológico, modelo de datos con diagrama ER en Mermaid (15 tablas), descripción de módulos, chatbot + batería, tabla completa de los 8 KPIs con valores semilla a 30 y 60 días, uso de IA y seguridad/pruebas/limitaciones.
- Qué se corrigió o rechazó, y por qué:
  - Se precisó en el resumen y en la tabla de stack que el cliente web React + Vite corresponde a la arquitectura definida en `MVP.md` y pendiente de integración por el módulo frontend, evitando presentarlo como código ya existente en este repositorio.
  - Se amplió el detalle de sanitización CSV en la sección 9 para reflejar los seis prefijos neutralizados en `CsvExportUtil` (`=`, `+`, `-`, `@`, `\t`, `\r`) y se re-ejecutó la suite `mvnw.cmd test -B` (`128` pruebas exitosas, `0` fallos/errores/omitidas) pasando variables locales para PostgreSQL en Docker.

## [F1-03 a F4-08] Integración de módulos frontend (2026-11-30)
- Herramienta/modelo: Copilot SDK
- Prompt (resumen o texto): Ampliar el frontend para incluir todas las funciones disponibles en el backend; conservar el estilo existente, presentar acciones según los roles actuales y organizar las pantallas por módulo.
- Qué generó:
  - Vistas conectadas para proveedores, productos, inventario y ajustes, pedidos de compra, ventas, clientes e historial, reportes CSV, agentes IA, aprobación humana, chatbot e historiales de trazabilidad. Se conserva el dashboard y se muestra el estado de `/health`.
  - Componentes compartidos para tablas, solicitudes, errores de validación y estados vacíos/carga/error; la API sigue usando el cliente Axios con JWT centralizado.
- Qué se corrigió o rechazó, y por qué:
  - Se mantuvo la autorización efectiva en el backend; la interfaz solo oculta acciones según rol y no añade módulos, roles ni dependencias.
  - Se ejecutaron `npm run build` y `npm run lint` en `frontend/`; ambos finalizaron correctamente.
