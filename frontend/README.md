# SuperAndes Frontend

Panel web de gestión construido con React, TypeScript y Vite. Incluye inicio de sesión JWT y pantallas integradas con los módulos disponibles en el backend.

## Requisitos

- Node.js 20.19+ o 22.12+
- Backend SuperAndes disponible (por defecto en `http://localhost:8080`)

## Ejecución local

```powershell
Copy-Item .env.example .env
npm install
npm run dev
```

Configura `VITE_API_URL` en `.env` si la API se ejecuta en otra dirección. Vite expone el frontend, por defecto, en `http://localhost:5173`.

## Aspectos técnicos

- `axios` centraliza las solicitudes, el tiempo límite y el encabezado `Authorization: Bearer`.
- El JWT y los roles se guardan en `sessionStorage`; se eliminan al cerrar sesión o si la API devuelve una sesión no autorizada.
- La navegación incluye dashboard, productos, proveedores, inventario, pedidos de compra, ventas, clientes, asistentes IA y reportes.
- Los datos del dashboard provienen de `/dashboard/kpis`, `/dashboard/graficos/ventas-sucursal`, `/dashboard/graficos/ventas-diarias` y `/dashboard/graficos/top-productos`.
- Las sucursales y categorías de los filtros se consultan desde `/sucursales` y `/productos`.
- Todos los filtros del panel se envían como `desde`, `hasta`, `sucursalId` y `categoria`.
- Recharts presenta las series del backend; las definiciones y fórmulas de KPI se muestran desde los datos que devuelve la API.
- SCM: CRUD autorizado de productos y proveedores, consulta de existencias, ajustes con historial, creación y transiciones de pedidos de compra.
- POS y CRM: registro/historial/detalle de ventas, clientes y compras asociadas.
- IA: análisis comercial y de inventario, aprobación humana explícita de recomendaciones, chatbot, historial y trazabilidad de agentes. Las respuestas muestran su etiqueta de validación humana.
- Reportes: descarga CSV de inventario crítico y ventas por sucursal. El estado del backend se consulta en `/health`.
- Las acciones de escritura se muestran según los roles `ADMIN` y `GERENTE`; la autorización definitiva permanece en el backend. Las pantallas manejan carga, estados vacíos, errores y errores de validación de la API.

## Despliegue

En Vercel, configura `VITE_API_URL` con la URL pública del backend. En el backend, agrega el dominio de Vercel a `ALLOWED_ORIGINS`; CORS no debe configurarse con `*`.

## Comprobaciones

```powershell
npm run build
npm run lint
```
