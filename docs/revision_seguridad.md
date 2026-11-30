# Revisión de seguridad del backend (`F5-05`)

Auditoría ejecutada sobre los **120 archivos Java** de `backend/src/main/java`, archivos de configuración, `.gitignore` e historial completo de Git (`2026-11-29`).

| Área revisada | Verificación ejecutada | Resultado | Evidencia principal |
|---|---|---|---|
| Secretos y `.env` | `git ls-files "*env*"` y `git log --all` buscando `.env`, `.pem`, `.key` y patrones `sk-`/`postgresql://` con credenciales | **Aprobado** | Solo existe [backend/.env.example](../backend/.env.example); `.gitignore` ignora `.env` y `*.env` |
| Autenticación y JWT | Revisión de `SecurityConfig`, `JwtService`, `AuthService` y pruebas `AuthAndJwtTest` | **Aprobado** | JWT HS256 con secreto >= 32 bytes por entorno, BCrypt para contraseñas, sesiones `STATELESS` |
| Endpoints públicos vs protegidos | Inspección de todos los `@RestController` y `@PreAuthorize` | **Aprobado** | Únicamente `/health`, `/auth/login`, `/swagger-ui/**` y `/v3/api-docs/**` son públicos; catálogos restringidos a `ADMIN` y operaciones a `ADMIN`/`GERENTE` |
| CORS | Revisión de `SecurityConfig.corsConfigurationSource` y `HealthAndSecurityTest` | **Aprobado** | Orígenes desde `ALLOWED_ORIGINS`; prohíbe `*` y valores vacíos lanzando `IllegalStateException` |
| Validaciones y errores | Inspección de `@Valid @RequestBody` y `GlobalExceptionHandler` | **Aprobado** | DTOs de entrada validados con Bean Validation; `@RestControllerAdvice` devuelve JSON uniforme (`400`, `401`, `403`, `404`, `405`, `409`, `500` sin filtrar detalles internos) |
| SQL e integridad | Revisión de `@Query`, `Specification` y `NamedParameterJdbcTemplate` | **Aprobado** | 100 % consultas parametrizadas; `ddl-auto=validate`, `open-in-view=false`, `BigDecimal` en dinero y `CHECK (cantidad >= 0)` en PostgreSQL |
| Trazabilidad y logs | Búsqueda de `log.*` con `password`, `secret`, `apiKey` o `token` | **Aprobado** | Cero credenciales o tokens impresos en logs; errores externos de `LlmClient` solo registran código HTTP o mensaje de red |

## Notas operativas antes de producción (Render + Supabase)

1. Configurar `JWT_SECRET` aleatoria de al menos 32 bytes en `backend/.env` (local) y en las variables de entorno de Render (nunca reutilizar valores cortos o placeholders de `.env.example`).
2. Configurar `ALLOWED_ORIGINS` con la URL exacta del frontend en Vercel (y `http://localhost:5173` solo en desarrollo local).
3. Configurar `LLM_API_KEY` (y opcionalmente `LLM_BASE_URL` / `LLM_MODEL`) solo en variables de entorno del runtime; si no se define o falla, los agentes e IA operan con respaldo determinista sin romper el servicio.
