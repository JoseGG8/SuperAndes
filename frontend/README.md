# SuperAndes Frontend

Panel web de gestión construido con React, TypeScript y Vite. Esta primera entrega incluye inicio de sesión JWT y el dashboard gerencial conectado a los endpoints de KPI y gráficos del backend.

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
- El JWT se guarda en `sessionStorage` y se elimina al cerrar sesión o cerrar la pestaña.
- Los datos del dashboard provienen de `/dashboard/kpis`, `/dashboard/graficos/ventas-sucursal`, `/dashboard/graficos/ventas-diarias` y `/dashboard/graficos/top-productos`.
- Las sucursales y categorías de los filtros se consultan desde `/sucursales` y `/productos`.
- Todos los filtros del panel se envían como `desde`, `hasta`, `sucursalId` y `categoria`.
- Recharts presenta las series del backend; las definiciones y fórmulas de KPI se muestran desde los datos que devuelve la API.
- Los demás módulos aparecen como navegación identificada, pero quedan pendientes de implementación e integración.

## Despliegue

En Vercel, configura `VITE_API_URL` con la URL pública del backend. En el backend, agrega el dominio de Vercel a `ALLOWED_ORIGINS`; CORS no debe configurarse con `*`.

## Comprobaciones

```powershell
npm run build
npm run lint
```
