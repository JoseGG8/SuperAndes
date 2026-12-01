# Batería de pruebas del chatbot (`F5-04`)

Registro verificable de **10 preguntas** ejecutadas sobre el endpoint `POST /ia/chatbot/preguntar` contra la base de datos semilla **Flyway V2** en PostgreSQL (`2026-11-29`, modo respaldo determinista tras respuesta HTTP `401` simulada del proveedor externo) y validadas de forma automatizada en [AiSeedIntegrationTest.java](../backend/src/test/java/co/superandes/AiSeedIntegrationTest.java).

- **Usuario autenticado de prueba:** `gerente@superandes.co` (`ROLE_GERENTE`)
- **Marca de transparencia obligatoria (`F4-08`):** todas las respuestas retornan `aiGenerated = true` y `disclaimer = "Generado por IA – requiere validación humana"`.
- **Trazabilidad (`chat_log`):** `GET /ia/chatbot/historial` confirmó **10** interacciones persistidas tras ejecutar la batería.

---

## 1. Resultados observados

| # | Pregunta | `hasEnoughInformation` | Herramienta(s) invocada(s) | Respuesta observada (resumen verificado) |
|---|---|---|---|---|
| 1 | ¿Cuáles son los productos con riesgo de agotamiento? | `true` | `riesgoAgotamiento` | `Riesgo de agotamiento: 26 ítems críticos (11 agotados). Prioridad inicial: Café Molido Tradicional 500g en Sede Centro (stock 0/15).` |
| 2 | ¿Cuál es la sucursal con menores ventas? | `true` | `sucursalMenoresVentas` | `Sucursal con menores ventas: Sede Poblado (1543200.00 COP en 70 ventas).` |
| 3 | ¿Cuáles son los productos más vendidos? | `true` | `productosMasVendidos` | `Productos más vendidos: #1 Papel Higiénico Triple Hoja x12 (46 uds, 869400.00 COP); #2 Detergente Líquido 2L (36 uds).` |
| 4 | ¿Qué proveedores tienen pedidos pendientes? | `true` | `proveedoresPedidosPendientes` | `Pedidos pendientes: 2 orden(es) con proveedor(es): Panadería y Snacks El Trigo, Aseo y Hogar Andino S.A..` |
| 5 | ¿Cuál es el valor de los KPIs y el margen bruto? | `true` | `consultarKpis` | `KPIs (2026-11-01 a 2026-11-30): Ventas totales: 7987500.00 COP; Ticket promedio: 38035.71 COP; Margen bruto %: 30.46 %; Nivel de agotamiento %: 15.00 %; Productos de baja rotación: 6 productos; Cumplimiento de pedidos %: 60.00 %; Clientes recurrentes: 25 clientes; Rotación de inventario: 0.16 veces.` |
| 6 | ¿Qué productos muestran baja rotación? | `true` | `productosBajaRotacion` | `Productos de baja rotación: 6 (ej. Frutos Secos Mix 150g, 0 uds vendidas y 285 uds en stock).` |
| 7 | ¿Cuánto fueron las ventas totales y el ticket promedio? | `true` | `consultarKpis` | `KPIs (2026-11-01 a 2026-11-30): Ventas totales: 7987500.00 COP; Ticket promedio: 38035.71 COP; Margen bruto %: 30.46 %; Nivel de agotamiento %: 15.00 %; Productos de baja rotación: 6 productos; Cumplimiento de pedidos %: 60.00 %; Clientes recurrentes: 25 clientes; Rotación de inventario: 0.16 veces.` |
| 8 | ¿Qué inventario está bajo mínimo para reponer en Sede Centro? | `true` | `riesgoAgotamiento` | `Riesgo de agotamiento: 26 ítems críticos (11 agotados). Prioridad inicial: Café Molido Tradicional 500g en Sede Centro (stock 0/15).` |
| 9 | ¿Cuál es el pronóstico del clima en Bogotá mañana? | `false` | *(ninguna)* | `No tengo información suficiente en los datos de SuperAndes para responder esa pregunta. Puedo responder sobre KPIs, ventas por sucursal, productos más vendidos, riesgo de agotamiento, baja rotación y pedidos pendientes a proveedores.` |
| 10 | ¿Quién ganó la final del mundial de fútbol? | `false` | *(ninguna)* | `No tengo información suficiente en los datos de SuperAndes para responder esa pregunta. Puedo responder sobre KPIs, ventas por sucursal, productos más vendidos, riesgo de agotamiento, baja rotación y pedidos pendientes a proveedores.` |

---

## 2. Coherencia con Dashboard y Agentes

- **KPIs:** las cifras devueltas por el chatbot en la ventana de 30 días (`7987500.00 COP`, `38035.71 COP`, `30.46 %`, `15.00 %`, `6 productos`, `60.00 %`, `25 clientes`, `0.16 veces`) coinciden exactamente con `GET /dashboard/kpis` y con las pruebas automatizadas de [DashboardSeedKpiTest.java](../backend/src/test/java/co/superandes/DashboardSeedKpiTest.java).
- **Fuera de alcance:** las preguntas 9 y 10 no invocan herramientas ni inventan datos; responden explícitamente sin información manteniendo la trazabilidad en `chat_log`.
