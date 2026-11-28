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
