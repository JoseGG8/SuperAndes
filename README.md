# SuperAndes — Sistema ERP Inteligente para Supermercados

Sistema ERP modular (**SCM + POS + CRM + Dashboard Gerencial + Agentes de IA + Chatbot**) para una cadena ficticia de 3 supermercados (*Sede Centro*, *Sede Norte* y *Sede Poblado*).

---

## 1. Estructura del repositorio

```text
SuperAndes/
├── backend/                  # API REST en Java 21 + Spring Boot 4.0.10 + PostgreSQL
│   ├── src/main/java/co/superandes/
│   │   ├── shared/           # JWT, Spring Security, CORS, /health y manejo global de errores
│   │   ├── scm/              # Proveedores, productos (baja lógica), inventario, ajustes y pedidos
│   │   ├── crm/              # Clientes e historial de compras
│   │   ├── pos/              # Sucursales, ventas transaccionales y reportes CSV POS
│   │   ├── dashboard/        # 8 KPIs gerenciales (solo lectura) y 3 gráficos
│   │   └── ai/               # Cliente LLM resiliente, trazabilidad, 2 agentes IA y chatbot
│   ├── src/main/resources/db/migration/
│   │   ├── V1__init_schema.sql
│   │   └── V2__seed_data.sql
│   ├── .env.example
│   ├── compose.yaml
│   └── Dockerfile
├── frontend/                 # React + TypeScript + Vite; dashboard con Recharts y Axios
└── docs/                     # MVP, plan de trabajo, contrato de endpoints, pruebas y prompts
    ├── MVP.md
    ├── plan_trabajo.md
    ├── modelo_datos.md
    ├── endpoints.md
    ├── pruebas_chatbot.md
    ├── revision_seguridad.md
    └── prompts.md
```

---

## 2. Requisitos previos

- **Opción recomendada (Docker):** Docker Desktop (con Docker Compose v2).
- **Opción local sin Docker para la app:** Java **21+**, Maven Wrapper incluido (`backend/mvnw` / `backend/mvnw.cmd`) y PostgreSQL **16**.
- **Frontend:** Node.js **20.19+** o **22.12+**.

---

## 3. Variables de entorno

Copia [backend/.env.example](backend/.env.example) a `backend/.env` (**no versionado**) y completa tus credenciales:

```powershell
Copy-Item backend\.env.example backend\.env
```

| Variable | Obligatoria | Descripción | Ejemplo / Valor por defecto |
|---|---|---|---|
| `DB_URL` | En nube / externo | URL JDBC de PostgreSQL (Docker usa el servicio `postgres` interno) | `jdbc:postgresql://localhost:5432/superandes` |
| `DB_USER` | En nube / externo | Usuario de PostgreSQL | `superandes` |
| `DB_PASSWORD` | En nube / externo | Contraseña de PostgreSQL | `superandes` |
| `JWT_SECRET` | **Sí** | Clave HMAC-SHA256 de **al menos 32 bytes** para firmar JWT | Generar aleatoriamente (ver abajo) |
| `ALLOWED_ORIGINS` | **Sí** | Lista separada por comas de orígenes CORS permitidos (**nunca `*`**) | `http://localhost:5173` |
| `LLM_API_KEY` | Opcional | Clave del proveedor LLM compatible con Chat Completions; si se omite, la IA usa respaldo determinista | `<clave>` |
| `LLM_BASE_URL` | Opcional | Endpoint base del proveedor LLM | `https://api.openai.com/v1` |
| `LLM_MODEL` | Opcional | Identificador del modelo LLM | `gpt-4o-mini` |

### Generar un `JWT_SECRET` válido (>= 32 bytes)

- **PowerShell:**
  ```powershell
  $b = New-Object byte[] 48; [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
  ```
- **Linux / macOS / Git Bash:**
  ```bash
  openssl rand -base64 48
  ```

---

## 4. Ejecución local con Docker Compose

Desde la carpeta `backend/`:

```bash
cd backend
docker compose up --build -d
```

Esto levanta:
- `superandes-postgres` (`postgres:16-alpine`) en el puerto `5432`.
- `superandes-backend` (Spring Boot) en el puerto `8080`, aplicando automáticamente **Flyway `V1` y `V2`** y validando el esquema Hibernate (`ddl-auto=validate`).

Para reiniciar la base de datos local desde cero con la semilla limpia:

```bash
cd backend
docker compose down -v
docker compose up --build -d
```

Verificación rápida:
- Salud: `GET http://localhost:8080/health` → `200 {"status":"UP","service":"backend",...}`
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

---

## 5. Ejecución local del frontend

```powershell
Set-Location frontend
Copy-Item .env.example .env
npm install
npm run dev
```

`VITE_API_URL` debe apuntar al backend (por defecto `http://localhost:8080`). Inicia el backend con su configuración de base de datos antes de iniciar sesión en el panel. El usuario se autentica contra `POST /auth/login`; los KPI y gráficos se cargan desde los endpoints de dashboard existentes.

Para producción, configura `VITE_API_URL` en el entorno de compilación de Vercel y agrega el dominio de Vercel a `ALLOWED_ORIGINS` en el backend. No incluyas secretos del backend en las variables `VITE_*`, porque se incorporan al bundle del navegador.

La entrega inicial contiene la pantalla de acceso y el dashboard gerencial responsive con filtros por periodo, sucursal y categoría, ocho KPI con sus fichas técnicas y tres gráficos. Los módulos de inventario, ventas, clientes y asistentes de IA están identificados en la navegación, pero pendientes de sus pantallas e integración frontend. Consulta [`frontend/README.md`](./frontend/README.md) para comandos de validación y detalles técnicos.

---

## 6. Credenciales demo académicas (Flyway `V2`)

> Todos los datos semilla son 100 % ficticios.

| Rol | Correo | Contraseña | Permisos clave |
|---|---|---|---|
| `ADMIN` | `admin@superandes.co` | `Admin123!` | Acceso total (incluye CRUD de proveedores y productos) |
| `GERENTE` | `gerente@superandes.co` | `Gerente123!` | Consulta operativa, ajustes de inventario, ventas, pedidos, CRM, dashboard, reportes e IA |

---

## 7. Ejecución de pruebas automatizadas

Con PostgreSQL activo en `localhost:5432/superandes` (por ejemplo levantado con Docker Compose):

- **Windows (PowerShell):**
  ```powershell
  cd backend
  $env:DB_URL='jdbc:postgresql://localhost:5432/superandes'
  $env:DB_USER='superandes'
  $env:DB_PASSWORD='superandes'
  .\mvnw.cmd clean test -B
  ```
- **Linux / macOS:**
  ```bash
  cd backend
  DB_URL=jdbc:postgresql://localhost:5432/superandes DB_USER=superandes DB_PASSWORD=superandes ./mvnw clean test -B
  ```

La suite ejecuta pruebas unitarias (`Mockito`), pruebas WebMvc con Spring Security/JWT y pruebas de integración reales contra PostgreSQL + Flyway `V2` ([DashboardSeedKpiTest](backend/src/test/java/co/superandes/DashboardSeedKpiTest.java) y [AiSeedIntegrationTest](backend/src/test/java/co/superandes/AiSeedIntegrationTest.java)).

---

## 8. Módulos y endpoints principales

El contrato completo con esquemas de entrada/salida vive en Swagger (`/v3/api-docs`) y está resumido en [docs/endpoints.md](docs/endpoints.md):

- **Sistema y auth:** `GET /health`, `POST /auth/login`
- **SCM:** `/proveedores`, `/productos`, `/inventario`, `/inventario/ajustes`, `/pedidos-compra` (`PENDIENTE → APROBADO → RECIBIDO / CANCELADO`)
- **POS y CRM:** `/sucursales`, `/ventas`, `/clientes`, `/clientes/{id}/compras`
- **Dashboard y reportes:** `/dashboard/kpis`, `/dashboard/graficos/{ventas-sucursal,ventas-diarias,top-productos}`, `/reportes/inventario-critico`, `/reportes/ventas-sucursal`
- **IA y trazabilidad:**
  - `POST /ia/agentes/comercial/analizar`
  - `POST /ia/agentes/inventario/analizar`
  - `POST /ia/agentes/inventario/aprobar-pedido` (`ADMIN`, `GERENTE`)
  - `GET /ia/agentes/logs`
  - `POST /ia/chatbot/preguntar`
  - `GET /ia/chatbot/historial`

---

## 9. Despliegue en la nube (Render + Supabase)

- **Base de datos:** crear proyecto en **Supabase** y usar la cadena JDBC del **pooler** en `DB_URL` (`DB_USER`, `DB_PASSWORD`).
- **Backend en Render:** construir desde [backend/Dockerfile](backend/Dockerfile) (*Root Directory:* `backend`). La JVM arranca por defecto con `JAVA_OPTS=-Xmx350m` y escucha en `${PORT:8080}`.
- **Seguridad en producción:** definir `JWT_SECRET` (>= 32 bytes), `ALLOWED_ORIGINS` con el dominio de Vercel y `LLM_API_KEY` únicamente en el panel de variables de entorno de Render.
