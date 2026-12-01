import { useState, type FormEvent } from 'react'
import { api } from './api'
import {
  formatDate,
  formatMoney,
  todayPlusDays,
  useApiList,
  useMutation,
} from './operationsShared'
import type {
  AgentLog,
  ChatAnswer,
  ChatHistory,
  CommercialAnalysis,
  InventoryAnalysis,
  InventoryRecommendation,
  Product,
  Supplier,
} from './operationsShared'
import { DataTable, ModuleFrame, MutationFeedback } from './operationUi'
import type { TableColumn } from './operationUi'

function AiNotice({ disclaimer }: { disclaimer: string }) {
  return <p className="ai-notice"><span>✦ IA</span> {disclaimer || 'Generado por IA – requiere validación humana'}</p>
}

function RecommendationApproval({
  recommendation,
  suppliers,
  onApprove,
}: {
  recommendation: InventoryRecommendation
  suppliers: Supplier[]
  onApprove: (body: { productId: number; branchId: number; quantity: number; promisedDate: string; supplierId?: number }) => Promise<void>
}) {
  const [quantity, setQuantity] = useState(String(recommendation.suggestedQuantity))
  const [promisedDate, setPromisedDate] = useState(todayPlusDays(7))
  const [supplierId, setSupplierId] = useState('')

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!window.confirm(`¿Aprobar manualmente la reposición de ${recommendation.productName}?`)) return
    await onApprove({
      productId: recommendation.productId,
      branchId: recommendation.branchId,
      quantity: Number(quantity),
      promisedDate,
      ...(supplierId ? { supplierId: Number(supplierId) } : {}),
    })
  }

  return (
    <details className="recommendation-approval">
      <summary>Aprobar y crear pedido</summary>
      <form className="module-form module-form-grid" onSubmit={(event) => void submit(event)}>
        <label className="module-field">Cantidad aprobada<input type="number" min="1" step="1" value={quantity} onChange={(event) => setQuantity(event.target.value)} required /></label>
        <label className="module-field">Entrega prometida<input type="date" min={todayPlusDays(0)} value={promisedDate} onChange={(event) => setPromisedDate(event.target.value)} required /></label>
        <label className="module-field">Proveedor<select value={supplierId} onChange={(event) => setSupplierId(event.target.value)}><option value="">Proveedor del producto ({recommendation.supplierName})</option>{suppliers.map((supplier) => <option key={supplier.id} value={supplier.id}>{supplier.name}</option>)}</select></label>
        <button className="module-button module-button-primary" type="submit">Confirmar aprobación</button>
      </form>
    </details>
  )
}

function AgentsPanel({ canApprove }: { canApprove: boolean }) {
  const branches = useApiList<{ id: number; name: string }>('/sucursales')
  const products = useApiList<Product>('/productos', { activo: true })
  const suppliers = useApiList<Supplier>('/proveedores', { activo: true })
  const mutation = useMutation()
  const [filters, setFilters] = useState({ desde: '', hasta: '', sucursalId: '', categoria: '', diasTendencia: '30', umbralBajaRotacion: '5', diasCoberturaObjetivo: '30' })
  const [commercial, setCommercial] = useState<CommercialAnalysis | null>(null)
  const [inventory, setInventory] = useState<InventoryAnalysis | null>(null)
  const [approvalConfirmation, setApprovalConfirmation] = useState('')
  const categories = [...new Set(products.items.map((product) => product.category))].sort()

  async function analyzeCommercial() {
    const body = {
      ...(filters.desde ? { desde: filters.desde } : {}),
      ...(filters.hasta ? { hasta: filters.hasta } : {}),
      ...(filters.sucursalId ? { sucursalId: Number(filters.sucursalId) } : {}),
      ...(filters.categoria ? { categoria: filters.categoria } : {}),
      ...(filters.diasTendencia ? { diasTendencia: Number(filters.diasTendencia) } : {}),
      ...(filters.umbralBajaRotacion ? { umbralBajaRotacion: Number(filters.umbralBajaRotacion) } : {}),
    }
    await mutation.run(async () => {
      const { data } = await api.post<CommercialAnalysis>('/ia/agentes/comercial/analizar', body)
      setCommercial(data)
    }, 'Análisis comercial completado.')
  }

  async function analyzeInventory() {
    const body = {
      ...(filters.sucursalId ? { sucursalId: Number(filters.sucursalId) } : {}),
      ...(filters.diasCoberturaObjetivo ? { diasCoberturaObjetivo: Number(filters.diasCoberturaObjetivo) } : {}),
    }
    await mutation.run(async () => {
      const { data } = await api.post<InventoryAnalysis>('/ia/agentes/inventario/analizar', body)
      setInventory(data)
    }, 'Análisis de inventario completado.')
  }

  async function approveRecommendation(body: { productId: number; branchId: number; quantity: number; promisedDate: string; supplierId?: number }) {
    setApprovalConfirmation('')
    await mutation.run(async () => {
      const { data } = await api.post<{ message: string; order: { id: number; status: string } }>('/ia/agentes/inventario/aprobar-pedido', body)
      setApprovalConfirmation(`${data.message} Pedido #${data.order.id} · ${data.order.status}.`)
    }, 'Aprobación registrada y pedido creado en estado pendiente.')
  }

  return (
    <div className="module-stack">
      <section className="module-card">
        <h2>Parámetros de análisis</h2>
        <div className="module-form module-form-grid">
          <label className="module-field">Desde<input type="date" max={filters.hasta || undefined} value={filters.desde} onChange={(event) => setFilters((current) => ({ ...current, desde: event.target.value }))} /></label>
          <label className="module-field">Hasta<input type="date" min={filters.desde || undefined} value={filters.hasta} onChange={(event) => setFilters((current) => ({ ...current, hasta: event.target.value }))} /></label>
          <label className="module-field">Sucursal<select value={filters.sucursalId} onChange={(event) => setFilters((current) => ({ ...current, sucursalId: event.target.value }))}><option value="">Todas</option>{branches.items.map((branch) => <option key={branch.id} value={branch.id}>{branch.name}</option>)}</select></label>
          <label className="module-field">Categoría<select value={filters.categoria} onChange={(event) => setFilters((current) => ({ ...current, categoria: event.target.value }))}><option value="">Todas</option>{categories.map((category) => <option key={category}>{category}</option>)}</select></label>
          <label className="module-field">Días para tendencia<input type="number" min="1" value={filters.diasTendencia} onChange={(event) => setFilters((current) => ({ ...current, diasTendencia: event.target.value }))} /></label>
          <label className="module-field">Umbral de baja rotación<input type="number" min="0" value={filters.umbralBajaRotacion} onChange={(event) => setFilters((current) => ({ ...current, umbralBajaRotacion: event.target.value }))} /></label>
          <label className="module-field">Cobertura objetivo (días)<input type="number" min="1" value={filters.diasCoberturaObjetivo} onChange={(event) => setFilters((current) => ({ ...current, diasCoberturaObjetivo: event.target.value }))} /></label>
        </div>
        {branches.error && <p className="module-error" role="alert">{branches.error}</p>}
        {products.error && <p className="module-error" role="alert">{products.error}</p>}
        <div className="module-actions agent-actions">
          <button className="module-button module-button-primary" type="button" onClick={() => void analyzeCommercial()}>Ejecutar agente comercial</button>
          <button className="module-button module-button-primary" type="button" onClick={() => void analyzeInventory()}>Ejecutar agente de inventario</button>
        </div>
        <MutationFeedback {...mutation} />
        {approvalConfirmation && <p className="module-success" role="status">{approvalConfirmation}</p>}
      </section>

      {commercial && <section className="module-card">
        <div className="module-card-heading"><h2>Agente comercial</h2><span className="status-pill status-good">{commercial.usedLlm ? 'Con apoyo LLM' : 'Análisis determinista'}</span></div>
        <AiNotice disclaimer={commercial.disclaimer} />
        <p className="ai-summary">{commercial.executiveSummary}</p>
        {commercial.suggestedActions.length > 0 && <><h3>Acciones sugeridas</h3><ul className="detail-list">{commercial.suggestedActions.map((action, index) => <li key={index}>{action}</li>)}</ul></>}
        <div className="ai-results-grid">
          <div><h3>Ventas por sucursal</h3><ul className="compact-list">{commercial.salesByBranch.map((item) => <li key={item.branchId}>{item.branchName} · {formatMoney(item.totalSales)} · {item.salesCount} ventas</li>)}</ul></div>
          <div><h3>Productos con tendencia creciente</h3><ul className="compact-list">{commercial.growingProducts.map((item) => <li key={item.productId}>{item.productName} · {item.changePct}% · {item.suggestedAction}</li>)}</ul></div>
          <div><h3>Productos con tendencia decreciente</h3><ul className="compact-list">{commercial.decliningProducts.map((item) => <li key={item.productId}>{item.productName} · {item.changePct}% · {item.suggestedAction}</li>)}</ul></div>
          <div><h3>Baja rotación</h3><ul className="compact-list">{commercial.lowTurnoverProducts.map((item) => <li key={item.productId}>{item.productName} · {item.unitsSold} unidades vendidas · stock {item.totalStock}</li>)}</ul></div>
        </div>
        <h3>Productos más vendidos</h3>
        <ul className="compact-list">{commercial.topProducts.map((item) => <li key={item.productId}>{item.productName} · {item.unitsSold} unidades · {formatMoney(item.totalRevenue)}</li>)}</ul>
      </section>}

      {inventory && <section className="module-card">
        <div className="module-card-heading"><h2>Agente de inventario</h2><span className="status-pill status-warn">{inventory.totalCriticalItems} productos críticos</span></div>
        <AiNotice disclaimer={inventory.disclaimer} />
        <p className="ai-summary">{inventory.executiveSummary}</p>
        <p className="module-hint">Cobertura objetivo: {inventory.targetCoverageDays} días · Agente comercial consultado: {inventory.commercialAgentConsulted ? 'Sí' : 'No'} · Recomendaciones no ejecutadas automáticamente.</p>
        <div className="recommendation-list">
          {inventory.recommendations.map((item) => <article className="recommendation-card" key={`${item.productId}-${item.branchId}`}>
            <div className="module-card-heading"><div><h3>{item.productName}</h3><p>{item.category} · {item.branchName} · {item.supplierName}</p></div><span className={`status-pill ${item.priority.toLowerCase() === 'alta' ? 'status-warn' : 'status-good'}`}>{item.priority}</span></div>
            <p>{item.justification}</p>
            <div className="recommendation-metrics"><span>Stock: <strong>{item.currentStock}</strong></span><span>Mínimo: <strong>{item.minStock}</strong></span><span>Cobertura: <strong>{item.coverageDays} días</strong></span><span>Sugerido: <strong>{item.suggestedQuantity}</strong></span><span>Tendencia comercial: <strong>{item.commercialTrend}</strong></span></div>
            {canApprove && <RecommendationApproval recommendation={item} suppliers={suppliers.items} onApprove={approveRecommendation} />}
          </article>)}
          {inventory.recommendations.length === 0 && <p className="module-state">El análisis no encontró productos críticos que requieran recomendación.</p>}
        </div>
      </section>}
    </div>
  )
}

function ChatPanel() {
  const history = useApiList<ChatHistory>('/ia/chatbot/historial')
  const mutation = useMutation()
  const [question, setQuestion] = useState('')
  const [filters, setFilters] = useState({ desde: '', hasta: '', sucursalId: '', categoria: '' })
  const [answer, setAnswer] = useState<ChatAnswer | null>(null)
  const branches = useApiList<{ id: number; name: string }>('/sucursales')
  const products = useApiList<Product>('/productos', { activo: true })
  const categories = [...new Set(products.items.map((product) => product.category))].sort()

  async function ask(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const body = {
      pregunta: question,
      desde: filters.desde || null,
      hasta: filters.hasta || null,
      sucursalId: filters.sucursalId ? Number(filters.sucursalId) : null,
      categoria: filters.categoria || null,
    }
    const saved = await mutation.run(async () => {
      const { data } = await api.post<ChatAnswer>('/ia/chatbot/preguntar', body)
      setAnswer(data)
    }, 'Consulta completada.')
    if (saved) {
      setQuestion('')
      history.reload()
    }
  }

  const historyColumns: TableColumn<ChatHistory>[] = [
    { title: 'Fecha', render: (item) => formatDate(item.date) },
    { title: 'Pregunta', render: (item) => item.question },
    { title: 'Respuesta', render: (item) => <span className="history-answer">{item.answer}</span> },
    { title: 'Herramientas', render: (item) => item.toolsUsed || '—' },
  ]

  return (
    <div className="module-stack">
      <section className="module-card">
        <h2>Pregunta al asistente</h2>
        <p className="module-hint">El chatbot consulta datos del ERP y conserva el historial de esta cuenta.</p>
        <form className="module-form" onSubmit={(event) => void ask(event)}>
          <label className="module-field">Pregunta<textarea rows={3} value={question} onChange={(event) => setQuestion(event.target.value)} maxLength={1000} placeholder="Ej.: ¿Qué productos presentan mayor riesgo de agotamiento?" required /></label>
          <div className="module-form-grid">
            <label className="module-field">Desde<input type="date" max={filters.hasta || undefined} value={filters.desde} onChange={(event) => setFilters((current) => ({ ...current, desde: event.target.value }))} /></label>
            <label className="module-field">Hasta<input type="date" min={filters.desde || undefined} value={filters.hasta} onChange={(event) => setFilters((current) => ({ ...current, hasta: event.target.value }))} /></label>
            <label className="module-field">Sucursal<select value={filters.sucursalId} onChange={(event) => setFilters((current) => ({ ...current, sucursalId: event.target.value }))}><option value="">Todas</option>{branches.items.map((branch) => <option key={branch.id} value={branch.id}>{branch.name}</option>)}</select></label>
            <label className="module-field">Categoría<select value={filters.categoria} onChange={(event) => setFilters((current) => ({ ...current, categoria: event.target.value }))}><option value="">Todas</option>{categories.map((category) => <option key={category}>{category}</option>)}</select></label>
          </div>
          <button className="module-button module-button-primary" type="submit">Consultar</button>
        </form>
        <MutationFeedback {...mutation} />
        {answer && <article className="chat-answer">
          <AiNotice disclaimer={answer.disclaimer} />
          {!answer.hasEnoughInformation && <p className="module-hint">La respuesta indica que los datos disponibles no fueron suficientes para concluir.</p>}
          <p className="answer-text">{answer.answer}</p>
          <p className="module-hint">Herramientas consultadas: {answer.toolsUsed.length > 0 ? answer.toolsUsed.join(', ') : 'ninguna'} · {answer.usedLlm ? 'Redacción asistida por LLM' : 'Respuesta determinista'}</p>
          <details><summary>Ver datos utilizados</summary><pre className="json-snapshot">{JSON.stringify(answer.dataSnapshot, null, 2)}</pre></details>
        </article>}
      </section>
      <section className="module-card">
        <div className="module-card-heading"><h2>Historial de consultas</h2><button className="module-button module-button-quiet" type="button" onClick={history.reload}>Actualizar</button></div>
        <DataTable columns={historyColumns} rows={history.items} rowKey={(item) => item.id} loading={history.loading} error={history.error} onRetry={history.reload} emptyText="Todavía no hay consultas en el historial." />
      </section>
    </div>
  )
}

function LogsPanel() {
  const [agent, setAgent] = useState('')
  const logs = useApiList<AgentLog>('/ia/agentes/logs', agent ? { agente: agent } : {})
  const history = useApiList<ChatHistory>('/ia/chatbot/historial')
  const agentColumns: TableColumn<AgentLog>[] = [
    { title: 'Fecha', render: (item) => formatDate(item.date) },
    { title: 'Agente', render: (item) => item.agent },
    { title: 'Acción', render: (item) => item.action },
    { title: 'Entrada', render: (item) => <span className="history-answer">{item.input}</span> },
    { title: 'Salida', render: (item) => <span className="history-answer">{item.output}</span> },
  ]
  const chatColumns: TableColumn<ChatHistory>[] = [
    { title: 'Fecha', render: (item) => formatDate(item.date) },
    { title: 'Usuario', render: (item) => item.userId },
    { title: 'Pregunta', render: (item) => item.question },
    { title: 'Herramientas', render: (item) => item.toolsUsed || '—' },
  ]

  return (
    <div className="module-stack">
      <section className="module-card">
        <div className="module-card-heading"><h2>Ejecuciones de agentes</h2><label className="module-field compact-field">Agente<input value={agent} onChange={(event) => setAgent(event.target.value)} placeholder="Filtrar nombre" /></label></div>
        <DataTable columns={agentColumns} rows={logs.items} rowKey={(item) => item.id} loading={logs.loading} error={logs.error} onRetry={logs.reload} emptyText="No hay ejecuciones de agentes para ese filtro." />
      </section>
      <section className="module-card">
        <div className="module-card-heading"><h2>Historial del chatbot</h2><button className="module-button module-button-quiet" type="button" onClick={history.reload}>Actualizar</button></div>
        <DataTable columns={chatColumns} rows={history.items} rowKey={(item) => item.id} loading={history.loading} error={history.error} onRetry={history.reload} emptyText="No hay conversaciones registradas." />
      </section>
    </div>
  )
}

export default function AiOperations({ roles }: { roles: string[] }) {
  const [section, setSection] = useState<'agents' | 'chat' | 'logs'>('agents')
  const canApprove = roles.includes('ADMIN') || roles.includes('GERENTE')
  return (
    <ModuleFrame title="Asistentes de IA" description="Análisis con cifras verificables, recomendaciones sujetas a aprobación humana y chatbot conectado a datos del ERP.">
      <nav className="module-tabs" aria-label="Secciones de asistentes">
        <button className={section === 'agents' ? 'selected' : ''} type="button" onClick={() => setSection('agents')}>Agentes</button>
        <button className={section === 'chat' ? 'selected' : ''} type="button" onClick={() => setSection('chat')}>Chatbot</button>
        <button className={section === 'logs' ? 'selected' : ''} type="button" onClick={() => setSection('logs')}>Trazabilidad e historial</button>
      </nav>
      {section === 'agents' ? <AgentsPanel canApprove={canApprove} /> : section === 'chat' ? <ChatPanel /> : <LogsPanel />}
    </ModuleFrame>
  )
}
