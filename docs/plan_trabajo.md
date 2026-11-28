# Plan de ejecución: Sistema ERP inteligente "SuperAndes"

**Equipo:** Jose (backend) y Jerónimo (frontend)
**Fecha límite de entrega:** 4 de diciembre de 2026
**Documento de referencia:** `MVP_SuperAndes.md`

---

## 1. Convenciones

### 1.1 Responsables

| Marca | Significado |
|---|---|
| **J** | Jose (backend, base de datos, IA, despliegue de la API) |
| **E** | Jerónimo (frontend, despliegue en Vercel) |
| **J+E** | Trabajo conjunto |

### 1.2 Prioridad

| Marca | Significado |
|---|---|
| **P0** | Imprescindible: sin esto no se cumple un requisito obligatorio |
| **P1** | Importante: suma puntaje en la rúbrica |
| **P2** | Recortable si hay atraso |

### 1.3 Reglas de trabajo

- Monorepo con carpetas `/backend`, `/frontend` y `/docs`.
- Ramas cortas por tarea y *pull request* revisado por el otro integrante.
- **Contrato primero:** Jose publica el OpenAPI (springdoc) de cada módulo antes de implementarlo; Jerónimo trabaja contra ese contrato, con datos *mock* si hace falta.
- `docs/prompts.md` se actualiza al terminar cada sesión de trabajo con IA (es entregable).
- Capturas de pantalla y resultados de pruebas se guardan mientras se avanza, no al final.
- Ningún secreto en el repositorio: `.gitignore` y `.env.example` desde el primer commit.
- **Congelamiento de funcionalidades** al terminar la Fase 6; después solo se corrigen errores.

### 1.4 Definición de "terminado" (para cualquier tarea)

1. Funciona en el entorno desplegado, no solo en local.
2. Tiene validaciones y manejo de errores con mensajes comprensibles.
3. Está integrada en `main` mediante *pull request* revisado.
4. Si es evidencia de la rúbrica, tiene captura o prueba guardada.

---

## 2. Mapa de fases y dependencias

```
F0 Fundaciones
   ↓
F1 Seguridad y datos maestros (SCM base + CRM)
   ↓
F2 Flujo de negocio (POS + pedidos de compra)
   ↓
F3 KPI y dashboard
   ↓
F4 Inteligencia artificial (agentes + chatbot)
   ↓
F5 Integración, pruebas y seguridad
   ↓
F6 Documentación y entrega
```

Las tareas de frontend de cada fase dependen del contrato OpenAPI de la tarea de backend correspondiente, no de su implementación completa.

---

## 3. Tareas

### Fase 0. Fundaciones

| ID | Tarea | Resp. | Prior. | Depende de | Criterio de aceptación |
|---|---|---|---|---|---|
| F0-01 | Acordar modelo de datos y lista de endpoints por módulo | J+E | P0 | — | Documento en `/docs` aprobado por ambos |
| F0-02 | Crear repositorio, estructura de carpetas, `.gitignore`, `.env.example` y README inicial | J | P0 | — | Repo con permisos de acceso para el evaluador |
| F0-03 | Crear proyecto Spring Boot con paquetes `shared`, `scm`, `pos`, `crm`, `dashboard`, `ai` y dependencias (Web, JPA, Security, Validation, Flyway, PostgreSQL, springdoc) | J | P0 | F0-02 | La aplicación arranca y expone `/health` y Swagger UI |
| F0-04 | Crear proyecto en Supabase y configurar conexión por *pooler* | J | P0 | — | La aplicación conecta a la base desde local |
| F0-05 | Migración Flyway V1: esquema completo de las tablas | J | P0 | F0-01, F0-04 | Migración aplica sin errores; FK y restricciones CHECK creadas |
| F0-06 | Migración Flyway V2: datos semilla coherentes (sucursales, productos, proveedores, clientes, ventas, casos de stock crítico y pedidos tardíos) | J | P0 | F0-05 | Datos permiten verificar manualmente cada KPI |
| F0-07 | Dockerfile con JVM limitada y primer despliegue en Render | J | P0 | F0-03 | `/health` responde desde la URL pública |
| F0-08 | Proyecto React + Vite, router, librería de UI y Recharts | E | P0 | — | Aplicación arranca en local |
| F0-09 | Layout con sidebar de cuatro áreas (SCM, POS, CRM, Dashboard) y páginas vacías | E | P0 | F0-08 | Navegación funcional entre las cuatro áreas |
| F0-10 | Capa de API (axios, interceptor JWT, manejo de errores) y variable `VITE_API_URL` | E | P0 | F0-08 | Las llamadas usan una única configuración de URL base |
| F0-11 | Primer despliegue en Vercel | E | P0 | F0-09 | URL pública accesible |
| F0-12 | Configurar CORS y verificar comunicación Vercel ↔ Render | J+E | P0 | F0-07, F0-11 | El frontend desplegado consume `/health` del backend |
| F0-13 | Configurar ping periódico (UptimeRobot) contra el backend | J | P2 | F0-07 | Servicio no se duerme durante el desarrollo |

### Fase 1. Seguridad y datos maestros

| ID | Tarea | Resp. | Prior. | Depende de | Criterio de aceptación |
|---|---|---|---|---|---|
| F1-01 | Autenticación JWT con BCrypt y roles `ADMIN` y `GERENTE`; usuarios semilla | J | P0 | F0-05 | `POST /auth/login` devuelve token; endpoints protegidos rechazan sin token |
| F1-02 | Manejador global de excepciones (`@ControllerAdvice`) con formato de error JSON uniforme | J | P0 | F0-03 | Errores de validación y negocio devuelven estructura consistente |
| F1-03 | SCM: CRUD de proveedores | J | P0 | F1-01 | Pruebas manuales y Swagger OK |
| F1-04 | SCM: CRUD de productos con baja lógica y validaciones | J | P0 | F1-03 | No se permiten costos o precios negativos |
| F1-05 | SCM: consulta de inventario y ajuste manual con motivo (sin stock negativo) | J | P0 | F1-04 | Ajuste queda en `ajuste_inventario` |
| F1-06 | CRM: crear y consultar clientes (documento único) | J | P1 | F1-01 | Documento duplicado devuelve error claro |
| F1-07 | Publicar OpenAPI de SCM y CRM | J | P0 | F1-03 | Contrato disponible antes de que el frontend lo consuma |
| F1-08 | Pantalla de login y rutas protegidas | E | P0 | F1-01 | Sin sesión se redirige al login |
| F1-09 | Componentes reutilizables: tabla, modal, formulario, notificaciones y manejo de errores de API | E | P0 | F0-10 | Usados por al menos tres pantallas |
| F1-10 | Pantallas de proveedores y productos (listar, crear, editar, desactivar) | E | P0 | F1-04, F1-09 | Validaciones visibles y mensajes de error del backend mostrados |
| F1-11 | Pantalla de inventario con alerta visual de stock bajo y formulario de ajuste | E | P0 | F1-05 | Productos bajo mínimo se distinguen visualmente |
| F1-12 | Pantalla de clientes (listar y crear) | E | P1 | F1-06 | Creación y consulta funcionan en producción |

### Fase 2. Flujo de negocio: ventas y pedidos de compra

| ID | Tarea | Resp. | Prior. | Depende de | Criterio de aceptación |
|---|---|---|---|---|---|
| F2-01 | POS: `POST /ventas` transaccional (valida stock, toma precio y costo del catálogo, descuenta inventario, calcula total) | J | P0 | F1-05 | Venta con stock insuficiente falla sin modificar datos |
| F2-02 | POS: historial y detalle de ventas con filtros por fecha y sucursal | J | P0 | F2-01 | Filtros devuelven resultados verificables con la semilla |
| F2-03 | SCM: pedidos de compra (crear, aprobar, recibir, cancelar) con control de transiciones de estado | J | P0 | F1-05 | Transición inválida devuelve error; recibir incrementa stock |
| F2-04 | Auditoría básica (usuario y fecha) en ventas y pedidos | J | P1 | F2-01, F2-03 | Registros consultables en base de datos |
| F2-05 | Publicar OpenAPI de POS y pedidos | J | P0 | — | Contrato disponible para el frontend |
| F2-06 | Pantalla de nueva venta (sucursal, ítems, cliente opcional, total y errores de stock) | E | P0 | F2-01 | Venta completa registrada desde la interfaz en producción |
| F2-07 | Pantalla de historial de ventas con filtros y detalle | E | P0 | F2-02 | Muestra datos reales |
| F2-08 | Pantallas de pedidos de compra con acciones según estado | E | P0 | F2-03 | Botones habilitados solo en estados válidos |
| F2-09 | Verificar el flujo venta → stock → pedido → recepción de forma manual en producción | J+E | P0 | F2-06, F2-08 | Flujo documentado con capturas |

### Fase 3. KPI y dashboard

| ID | Tarea | Resp. | Prior. | Depende de | Criterio de aceptación |
|---|---|---|---|---|---|
| F3-01 | Servicio de KPI: ventas totales, ticket promedio y margen bruto con filtros | J | P0 | F2-01 | Valores coinciden con cálculo manual sobre la semilla |
| F3-02 | Servicio de KPI: nivel de agotamiento, baja rotación y cumplimiento de pedidos | J | P0 | F2-03 | Valores coinciden con cálculo manual |
| F3-03 | Servicio de KPI: clientes recurrentes y rotación de inventario | J | P1 | F1-06 | Valores coinciden con cálculo manual |
| F3-04 | Endpoints para los tres gráficos (ventas por sucursal, ventas diarias, top 10 productos) | J | P0 | F3-01 | Respuestas aceptan los mismos filtros que los KPI |
| F3-05 | Pruebas JUnit de cada KPI contra los datos semilla | J | P0 | F3-01, F3-02 | Todas las pruebas pasan |
| F3-06 | Reportes CSV: inventario crítico y ventas por sucursal | J | P1 | F2-02 | Descarga válida y abrible en hoja de cálculo |
| F3-07 | Publicar OpenAPI del dashboard y reportes | J | P0 | — | Contrato disponible |
| F3-08 | Dashboard con *mocks*: tarjetas de KPI y maquetación | E | P0 | F3-07 | Diseño aprobado por ambos |
| F3-09 | Dashboard real: tarjetas, tres gráficos, filtros (fechas, sucursal, categoría) | E | P0 | F3-04 | Los filtros actualizan KPI y gráficos |
| F3-10 | Tooltip por KPI con nombre, definición, fórmula, periodo y fuente | E | P0 | F3-09 | Los 8 KPI muestran su definición |
| F3-11 | Texto de interpretación de resultados y explicación del uso de datos por agentes y chatbot | E | P1 | F3-09 | Visible en el dashboard |
| F3-12 | Botones de descarga de reportes CSV | E | P1 | F3-06 | Descarga funciona en producción |

### Fase 4. Inteligencia artificial

| ID | Tarea | Resp. | Prior. | Depende de | Criterio de aceptación |
|---|---|---|---|---|---|
| F4-01 | Cliente del LLM con timeouts, manejo de fallos, caché y clave por variable de entorno | J | P0 | F0-07 | Fallo del LLM no rompe la aplicación |
| F4-02 | Tablas y registro de trazabilidad: `agent_log` y `chat_log` | J | P0 | F0-05 | Toda ejecución de agente y chat queda registrada |
| F4-03 | Agente Comercial: funciones `ventasPorSucursal`, `ventasPorProducto`, `tendencia`, `bajaRotacion` y redacción con LLM | J | P0 | F3-04, F4-01 | Cifras de la respuesta coinciden con el dashboard |
| F4-04 | Agente de Inventario: funciones `productosBajoMinimo`, `stockPorSucursal`, `proveedorDe`, prioridad por cobertura en días y redacción con LLM | J | P0 | F2-03, F4-01 | Lista priorizada con justificación |
| F4-05 | Interacción: el Agente de Inventario consulta la tendencia al Agente Comercial y ajusta la cantidad sugerida | J | P0 | F4-03, F4-04 | Llamada interna visible en `agent_log` |
| F4-06 | Aprobación humana: endpoint que convierte una recomendación aprobada en pedido de compra | J | P0 | F4-04, F2-03 | Sin aprobación no se crea ningún pedido |
| F4-07 | Chatbot con *function calling* sobre los servicios de negocio y respuesta explícita de "sin información" | J | P0 | F4-01 | Pregunta sin respuesta posible recibe aviso claro |
| F4-08 | Etiqueta de IA y marca de validación humana en toda respuesta generada | J | P0 | F4-03 | Respuestas de la API incluyen indicador de origen IA |
| F4-09 | Respaldo determinista si el LLM falla (respuesta con datos de las herramientas) | J | P1 | F4-03, F4-07 | Con el LLM deshabilitado, los agentes devuelven datos sin redacción |
| F4-10 | Publicar OpenAPI de agentes y chatbot | J | P0 | — | Contrato disponible |
| F4-11 | Pantalla de agentes: ejecutar cada agente, ver recomendación, justificación e historial | E | P0 | F4-10 | Ambos agentes ejecutables desde la interfaz |
| F4-12 | Botón "Aprobar y crear pedido" con confirmación | E | P0 | F4-06, F4-11 | Pedido aparece en el módulo SCM tras aprobar |
| F4-13 | Interfaz del chatbot con etiqueta "Generado por IA – requiere validación humana" | E | P0 | F4-07 | Se muestra en cada respuesta |
| F4-14 | Visualización del registro de interacción entre agentes | E | P1 | F4-05 | Se puede ver qué consultó cada agente |

### Fase 5. Integración, pruebas y seguridad

| ID | Tarea | Resp. | Prior. | Depende de | Criterio de aceptación |
|---|---|---|---|---|---|
| F5-01 | Probar el flujo completo extremo a extremo en producción (Render + Vercel) | J+E | P0 | F4-12 | Flujo se ejecuta sin intervención en base de datos |
| F5-02 | Corregir fallos de integración, CORS y errores de despliegue | J+E | P0 | F5-01 | Lista de fallos cerrada |
| F5-03 | Pruebas JUnit de servicios críticos: ventas (stock), pedidos (transiciones) y agentes (funciones deterministas) | J | P0 | F4-06 | Pruebas pasan en local |
| F5-04 | Batería de 8 a 10 preguntas del chatbot, incluidas 2 sin respuesta, con resultados registrados | J | P0 | F4-07 | Tabla de resultados guardada en `/docs` |
| F5-05 | Revisión de seguridad: secretos, CORS, validaciones, endpoints protegidos y revisión del historial de git | J | P0 | F5-02 | Ningún secreto en el repositorio ni en su historial |
| F5-06 | Pruebas manuales de validaciones en la interfaz (formularios, errores de stock, transiciones inválidas) | E | P0 | F5-02 | Casos y resultados registrados con capturas |
| F5-07 | Pulido de usabilidad: estados de carga, vacío y mensajes de error | E | P1 | F5-02 | Ninguna pantalla queda en blanco ante error |
| F5-08 | Captura de las 8 pantallas obligatorias con título y descripción | E | P0 | F5-02 | Capturas legibles y numeradas según el enunciado |
| F5-09 | Capturas adicionales: validaciones, pruebas e interacción entre agentes | E | P1 | F5-02 | Al menos 3 capturas extra |
| F5-10 | Revisión cruzada: cada integrante recorre y puede explicar el código del otro | J+E | P0 | F5-02 | Ambos explican arquitectura, datos y agentes completos |
| F5-11 | **Congelamiento de funcionalidades** | J+E | P0 | F5-10 | Rama `main` etiquetada; solo se admiten correcciones |

### Fase 6. Documentación y entrega

| ID | Tarea | Resp. | Prior. | Depende de | Criterio de aceptación |
|---|---|---|---|---|---|
| F6-01 | README completo: instalación, variables de entorno, ejecución local y despliegue | J | P0 | F5-11 | Una persona externa lo ejecuta sin ayuda |
| F6-02 | Verificar `.env.example`, dependencias, scripts de base de datos y `docs/prompts.md` | J | P0 | F5-11 | Todos los archivos exigidos presentes |
| F6-03 | Informe: secciones 1 a 8 (portada, resumen, problema, justificación, objetivos, requerimientos, tecnologías, modelo de datos) | J | P0 | F5-11 | Texto completo con diagrama ER |
| F6-04 | Informe: secciones 9, 10, 11, 14 y 15 (módulos, chatbot, KPI con fórmulas, uso de IA, seguridad y limitaciones) | J | P0 | F5-11 | KPI con nombre, definición, fórmula, periodo y fuente |
| F6-05 | Informe: secciones 12 y 13 (evidencias gráficas, pruebas y resultados) | E | P0 | F5-08 | Capturas con título y descripción |
| F6-06 | Informe: usabilidad, interpretación del dashboard, conclusiones y mejoras (secciones 16) | E | P1 | F5-11 | Redactado |
| F6-07 | Informe: enlace al repositorio e instrucciones para ejecutar y probar (secciones 17 y 18) | E | P0 | F6-01 | Enlace válido |
| F6-08 | Ensamblar el PDF del informe (8 a 15 páginas) y revisión cruzada | E | P0 | F6-03 a F6-07 | PDF con las 18 secciones exigidas |
| F6-09 | Ensayo de explicación: cada integrante explica una parte del sistema que no desarrolló | J+E | P0 | F6-08 | Ambos responden preguntas técnicas del código completo |
| F6-10 | Prueba final desde cero siguiendo solo el README, con el servicio de Render despierto | J+E | P0 | F6-01 | Sistema funciona en producción |
| F6-11 | Verificar permisos de acceso al repositorio para el evaluador | J | P0 | F6-02 | Evaluador puede clonar el repositorio |
| F6-12 | Entregar: enlace de GitHub, PDF del informe e instrucciones | J+E | P0 | F6-10, F6-11 | Entrega realizada antes de la fecha límite, con margen |

---

## 4. Orden de recorte si hay atraso

Se recorta en este orden, de menor a mayor impacto en la rúbrica:

1. F3-06 y F3-12: dejar un solo reporte CSV.
2. F3-03: mantener mínimo 6 KPI (se pierden recurrentes y rotación de inventario).
3. Gráfico de ventas diarias (parte de F3-04 y F3-09).
4. F4-09, F4-14 y F0-13.
5. F1-06 y F1-12: CRM reducido solo a crear clientes.
6. Rol `GERENTE`: usar un solo rol.

**No se recorta:** flujo extremo a extremo (F2-09), dos agentes con interacción (F4-03 a F4-06), chatbot sobre datos reales (F4-07), etiqueta de IA (F4-08), pruebas básicas (F3-05, F5-03), repositorio con README y el informe.

## 5. Redistribución de carga

Si el backend se retrasa, Jerónimo toma el módulo CRM completo en backend (F1-06 y F3-03, parcialmente) porque es CRUD simple y vive en un paquete independiente, lo que evita conflictos. Si el frontend se retrasa, Jose asume las pantallas de solo lectura (historial de ventas y reportes).

## 6. Lista de verificación de entregables

| Entregable | Tareas que lo cubren | Estado |
|---|---|---|
| Aplicación funcional desplegada | F0-07, F0-11, F5-01, F6-10 | ☐ |
| Repositorio GitHub (código, README, `.env.example`, scripts de BD, datos de prueba, historial de prompts) | F0-02, F0-06, F6-01, F6-02, F6-11 | ☐ |
| 8 capturas obligatorias con título y descripción | F5-08, F5-09 | ☐ |
| Informe PDF (8 a 15 páginas, 18 secciones) | F6-03 a F6-08 | ☐ |
| Demostración verificable (capturas, repositorio e instrucciones) | F5-01, F6-10, F6-12 | ☐ |