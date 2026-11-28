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
