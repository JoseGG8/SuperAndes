# AGENTS.md: SuperAndes (ERP inteligente para supermercados)

Este archivo es la guía permanente para cualquier agente de IA que trabaje en este repositorio. Léelo completo antes de escribir código.

## 1. Proyecto

Sistema ERP (SCM + POS) con CRM básico para una cadena ficticia de 3 supermercados, con dashboard gerencial, chatbot y dos agentes de IA. Es un trabajo académico con fecha límite del 4 de diciembre de 2026, desarrollado por dos personas: **Jose (backend)** y **Jerónimo (frontend)**.

Documentos de referencia (en `/docs`):
- `MVP_SuperAndes.md`: alcance, requerimientos (RF/RNF), KPI, agentes, modelo de datos.
- `Plan_de_Ejecucion_SuperAndes.md`: tareas con ID (F0-01, F2-01, etc.).

**Regla de alcance:** implementa solo lo que está en el MVP. No agregues funcionalidades, módulos, roles ni KPI que no estén definidos. Si crees que falta algo, proponlo y espera confirmación.

## 2. Stack

| Capa | Tecnología |
|---|---|
| Backend | Java 21, Spring Boot 3.x (Web, Data JPA, Security, Validation), Flyway, springdoc-openapi |
| Base de datos | PostgreSQL en Supabase (conexión por *pooler*) |
| Frontend | React + Vite, React Router, axios, Recharts |
| IA | API de LLM con *function calling* (proveedor configurable por variable de entorno) |
| Pruebas | JUnit 5, Mockito |
| Despliegue | Render (Docker) para la API, Vercel para el frontend |

No agregues dependencias nuevas sin avisar y justificarlo. No inventes versiones: si dudas, consulta la documentación oficial.

## 3. Estructura del repositorio

```
/backend    → Spring Boot (paquete base co.superandes)
/frontend   → React + Vite
/docs       → MVP, plan, prompts.md, evidencias, resultados de pruebas
```

Paquetes del backend:

```
co.superandes
├── shared/     → seguridad (JWT), manejo de errores, auditoría
├── scm/        → productos, proveedores, inventario, pedidos de compra
├── pos/        → ventas, detalle de venta, sucursales
├── crm/        → clientes
├── dashboard/  → KPI (solo lectura)
└── ai/         → agentes, chatbot, cliente LLM, agent_log, chat_log
```

Dentro de cada módulo: `controller/`, `service/`, `repository/`, `domain/` (entidades), `dto/`.

## 4. Reglas de arquitectura

1. **Un módulo no usa repositorios ni entidades de otro.** Solo llama a los *services* públicos del otro módulo.
2. `dashboard` y `ai` son de **solo lectura** sobre los demás módulos. La única escritura de IA es crear un pedido de compra mediante `PurchaseOrderService`, y solo tras aprobación humana explícita.
3. Los controllers solo reciben DTOs y devuelven DTOs. **Nunca expongas entidades JPA** en la API.
4. La lógica de negocio vive en los *services*, no en los controllers ni en los repositorios.
5. Los cálculos de KPI y las funciones de los agentes son **consultas deterministas y verificables**. El LLM nunca calcula cifras: solo explica y redacta resultados que ya calculó el código.

## 5. Convenciones de backend

- Inyección por constructor. Sin `@Autowired` en campos.
- Validación con Bean Validation (`@Valid`, `@NotBlank`, `@Positive`, etc.) en los DTO de entrada.
- Errores de negocio mediante excepciones propias, manejadas por un único `@ControllerAdvice` que devuelve un JSON uniforme (`timestamp`, `status`, `error`, `message`, `path`).
- Transacciones con `@Transactional` en los *services*. Registrar una venta, descontar stock y registrar al cliente ocurre en **una sola transacción**.
- Precios y costos con `BigDecimal`. Nunca `double` ni `float` para dinero.
- Fechas con `java.time` (`Instant` o `LocalDate`).
- Baja lógica en productos y proveedores (campo `activo`); no se borran físicamente.
- Nombres de clases, métodos y variables en inglés. Mensajes al usuario y documentación en español.
- Documenta cada endpoint con anotaciones de springdoc; el OpenAPI es el contrato con el frontend.

## 6. Base de datos

- El esquema cambia **solo con migraciones Flyway** (`db/migration/V{n}__descripcion.sql`). Nunca edites una migración ya aplicada: crea una nueva.
- `spring.jpa.hibernate.ddl-auto=validate`. Nunca `update` ni `create`.
- Restricciones en base de datos además de las validaciones en código: FK, `CHECK (cantidad >= 0)`, unicidad de `(producto_id, sucursal_id)` en inventario y de `documento` en clientes.
- `detalle_venta` guarda `precio_unitario` y `costo_unitario` al momento de la venta. El margen histórico se calcula con esos valores, nunca con el costo actual del producto.
- Los datos semilla son 100 % ficticios.

## 7. Reglas críticas de negocio

- **Stock insuficiente:** una venta que deje stock negativo debe fallar completa, sin modificar datos. Para evitar condiciones de carrera, descuenta con un `UPDATE ... SET cantidad = cantidad - :n WHERE ... AND cantidad >= :n` atómico, o con bloqueo pesimista.
- **Precios:** el backend toma precio y costo del catálogo. Ignora cualquier precio que envíe el cliente.
- **Pedidos de compra:** estados `PENDIENTE → APROBADO → RECIBIDO` o `CANCELADO`. Cualquier otra transición devuelve error. Solo `RECIBIDO` incrementa el stock, y lo hace una única vez.
- **KPI:** las fórmulas están en `MVP_SuperAndes.md`, sección 8. No las modifiques sin confirmación.

## 8. Seguridad

- Autenticación con JWT y contraseñas con BCrypt. Roles: `ADMIN` y `GERENTE`.
- CORS restringido a los orígenes definidos en variables de entorno. **Nunca `*`.**
- Usa la API actual de Spring Security (`SecurityFilterChain` con lambdas). No uses `WebSecurityConfigurerAdapter`.
- Todas las consultas son parametrizadas (JPA o parámetros nombrados). Nunca concatenes texto de usuario en SQL.
- **Secretos:** cualquier clave, URL de base de datos o contraseña va en variables de entorno. Nunca en el código, en archivos versionados ni en logs.
- **No leas, imprimas ni modifiques el archivo `.env`.** Si necesitas una variable nueva, agrégala a `.env.example` con un valor de ejemplo.
- No registres en logs datos personales ni tokens.

## 9. Reglas para IA (agentes y chatbot)

- Los agentes y el chatbot obtienen los datos llamando a **funciones de los services** (*function calling*), nunca inventando cifras.
- Si no hay datos suficientes, la respuesta debe decir explícitamente que no hay información. Nunca rellenar con suposiciones.
- Toda salida de IA se marca con un indicador de origen IA y la etiqueta *"Generado por IA – requiere validación humana"*.
- Toda ejecución de agente y toda conversación se registra en `agent_log` y `chat_log`. La llamada del Agente de Inventario al Agente Comercial también se registra.
- Las llamadas al LLM llevan **timeout**, manejo de errores y caché cuando sea posible. Si el LLM falla, el sistema devuelve los datos calculados sin redacción, sin romper la aplicación.
- Ninguna recomendación se ejecuta automáticamente. Crear un pedido requiere aprobación humana.
- No hagas llamadas al LLM dentro de bucles. Respeta los límites de la capa gratuita.

## 10. Pruebas

- Escribe pruebas JUnit para: cada KPI (contra los datos semilla), venta transaccional (incluido el caso de stock insuficiente), transiciones de pedidos y funciones deterministas de los agentes.
- **Los valores esperados de los KPI los define el equipo a mano**, no el agente. Si el valor esperado y el calculado difieren, el código es el sospechoso hasta demostrar lo contrario.
- Ejecuta las pruebas antes de dar una tarea por terminada y reporta el resultado real, sin afirmar que pasan si no las ejecutaste.

## 11. Frontend (resumen para Jerónimo)

- Un módulo de la interfaz por área: SCM, POS, CRM, Dashboard (más Agentes y Chat).
- Toda llamada a la API pasa por una única capa (`src/api/`) con axios, interceptor JWT y manejo de errores centralizado. La URL base viene de `VITE_API_URL`.
- Cada pantalla maneja tres estados: cargando, vacío y error, con mensajes comprensibles.
- Muestra los errores de validación que devuelve el backend junto al campo correspondiente.
- Las respuestas de IA se muestran siempre con la etiqueta de IA visible.
- El frontend desarrolla contra el OpenAPI del backend. Si falta un endpoint, usa datos *mock* y avisa; no inventes la forma de la respuesta.
- Componentes reutilizables (tabla, modal, formulario, notificaciones) en `src/components/`.

## 12. Flujo de trabajo

1. Trabaja **una tarea del plan por vez**, identificada por su ID (por ejemplo, `F2-01`), en una rama propia.
2. Antes de escribir código, propone un diseño breve: clases, endpoints, casos límite. Espera confirmación.
3. Implementa en pasos pequeños. No generes un módulo completo de una sola vez.
4. Compila y ejecuta las pruebas después de cada paso.
5. Commits pequeños con mensajes claros (`feat(pos): registrar venta transaccional`).
6. Al terminar, resume qué cambiaste, qué archivos tocaste y qué puntos consideras frágiles.
7. Si algo falla 2 o 3 veces seguidas, detente, explica lo que entiendes del problema y pregunta, en lugar de seguir probando variaciones.

## 13. Prohibido

- Agregar funcionalidades fuera del MVP (segmentación de clientes, puntos, PQR, roles extra, etc.).
- Usar `ddl-auto=update`, `double` para dinero o CORS abierto.
- Exponer entidades JPA en la API.
- Incluir secretos o datos personales reales en código, prompts, logs o repositorio.
- Borrar o reescribir migraciones Flyway ya aplicadas.
- Instalar dependencias o hacer cambios de infraestructura sin avisar.
- Dar por terminada una tarea sin haber ejecutado el código o las pruebas.

## 14. Registro de prompts

Al final de cada sesión, agrega una entrada en `docs/prompts.md` con este formato:

```
## [ID tarea] Título (fecha)
- Herramienta/modelo:
- Prompt (resumen o texto):
- Qué generó:
- Qué se corrigió o rechazó, y por qué:
```