import { lazy, Suspense, useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import axios from 'axios'
import {
  AlertTriangle,
  ArrowDownRight,
  ArrowUpRight,
  BarChart3,
  Boxes,
  CalendarDays,
  CheckCircle2,
  ChevronDown,
  CircleHelp,
  ClipboardList,
  CreditCard,
  FileText,
  Leaf,
  LogOut,
  PackageCheck,
  Search,
  ShoppingBasket,
  Sparkles,
  Store,
  Truck,
  Users,
} from 'lucide-react'
import { api } from './api'
import type { Branch, DashboardData, DashboardFilters, DashboardKpisResponse, KpiMetric, Product } from './types'
import Operations from './Operations'
import type { OperationsPage } from './operationsShared'
import './App.css'

const LazyDashboardCharts = lazy(() => import('./DashboardCharts'))

interface Session {
  token: string
  email: string
  roles: string[]
}

const SESSION_TOKEN_KEY = 'superandes.token'
const SESSION_EMAIL_KEY = 'superandes.email'
const SESSION_ROLES_KEY = 'superandes.roles'

type WorkspacePage = 'dashboard' | OperationsPage

const PAGE_TITLES: Record<WorkspacePage, string> = {
  dashboard: 'Dashboard',
  products: 'Productos',
  suppliers: 'Proveedores',
  inventory: 'Inventario',
  orders: 'Pedidos de compra',
  sales: 'Ventas',
  customers: 'Clientes',
  agents: 'Asistentes de IA',
  reports: 'Reportes',
}

function getStoredSession(): Session | null {
  const token = sessionStorage.getItem(SESSION_TOKEN_KEY)
  const email = sessionStorage.getItem(SESSION_EMAIL_KEY)

  if (!token || !email) return null

  return {
    token,
    email,
    roles: sessionStorage.getItem(SESSION_ROLES_KEY)?.split(',').filter(Boolean) ?? [],
  }
}

function saveSession(session: Session) {
  sessionStorage.setItem(SESSION_TOKEN_KEY, session.token)
  sessionStorage.setItem(SESSION_EMAIL_KEY, session.email)
  sessionStorage.setItem(SESSION_ROLES_KEY, session.roles.join(','))
}

function clearSession() {
  sessionStorage.removeItem(SESSION_TOKEN_KEY)
  sessionStorage.removeItem(SESSION_EMAIL_KEY)
  sessionStorage.removeItem(SESSION_ROLES_KEY)
}

function localDateString(date: Date) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function initialFilters(): DashboardFilters {
  const today = new Date()
  const from = new Date(today)
  from.setDate(today.getDate() - 29)

  return {
    desde: localDateString(from),
    hasta: localDateString(today),
    sucursalId: '',
    categoria: '',
  }
}

function formatCurrency(value: number) {
  return new Intl.NumberFormat('es-CO', {
    style: 'currency',
    currency: 'COP',
    maximumFractionDigits: 0,
  }).format(value)
}

function formatNumber(value: number) {
  return new Intl.NumberFormat('es-CO', { maximumFractionDigits: 2 }).format(value)
}

function formatKpi(metric: KpiMetric) {
  const value = Number(metric.value)

  if (metric.unit === 'COP') return formatCurrency(value)
  if (metric.unit === '%') return `${formatNumber(value)} %`
  if (metric.unit === 'veces') return `${formatNumber(value)} veces`
  return `${formatNumber(value)} ${metric.unit}`
}

function apiErrorMessage(error: unknown) {
  if (axios.isAxiosError(error)) {
    const message = error.response?.data?.message
    if (typeof message === 'string' && message.trim()) return message
    if (error.response?.status === 401) return 'Tu sesión expiró. Inicia sesión de nuevo.'
    if (!error.response) return 'No se pudo conectar con el servidor. Verifica que el backend esté disponible.'
  }

  return 'Ocurrió un error inesperado al cargar la información.'
}

function App() {
  const [session, setSession] = useState<Session | null>(getStoredSession)

  const handleLogin = useCallback((newSession: Session) => {
    saveSession(newSession)
    setSession(newSession)
  }, [])

  const handleLogout = useCallback(() => {
    clearSession()
    setSession(null)
  }, [])

  useEffect(() => {
    window.addEventListener('superandes:unauthorized', handleLogout)
    return () => window.removeEventListener('superandes:unauthorized', handleLogout)
  }, [handleLogout])

  return session
    ? <Dashboard session={session} onLogout={handleLogout} />
    : <Login onLogin={handleLogin} />
}

function Login({ onLogin }: { onLogin: (session: Session) => void }) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setSubmitting(true)

    try {
      const { data } = await api.post<Session>('/auth/login', { email, password })
      onLogin(data)
    } catch (requestError) {
      setError(apiErrorMessage(requestError))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main className="login-page">
      <section className="login-art" aria-label="SuperAndes">
        <div className="brand brand-light">
          <span className="brand-mark"><Store size={23} strokeWidth={2.2} /></span>
          <span>Super<span>Andes</span></span>
        </div>
        <div className="login-art-copy">
          <span className="eyebrow"><Leaf size={14} /> GESTIÓN CON VISIÓN</span>
          <h1>Todo fresco.<br />Todo bajo control.</h1>
          <p>Ventas, inventario y equipo en un solo lugar.</p>
        </div>
        <div className="login-art-decoration" aria-hidden="true">
          <span>✦</span><span>◉</span><span>✳</span>
        </div>
        <span className="login-art-caption">Sistema de gestión SuperAndes · 2026</span>
      </section>

      <section className="login-panel">
        <div className="login-form-wrap">
          <div className="mobile-brand brand">
            <span className="brand-mark"><Store size={21} /></span>
            <span>Super<span>Andes</span></span>
          </div>
          <span className="eyebrow">PORTAL DE GESTIÓN</span>
          <h2>Qué bueno verte</h2>
          <p className="login-subtitle">Ingresa con tu cuenta para continuar.</p>

          <form className="login-form" onSubmit={submit}>
            <label htmlFor="email">Correo electrónico</label>
            <input
              id="email"
              type="email"
              autoComplete="username"
              placeholder="nombre@superandes.co"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              required
            />
            <label htmlFor="password">Contraseña</label>
            <input
              id="password"
              type="password"
              autoComplete="current-password"
              placeholder="Ingresa tu contraseña"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
            />
            {error && <p className="form-error" role="alert">{error}</p>}
            <button className="button button-primary login-submit" type="submit" disabled={submitting}>
              {submitting ? 'Ingresando…' : 'Ingresar al panel'}
              <span aria-hidden="true">→</span>
            </button>
          </form>

          <p className="login-footnote"><CircleHelp size={15} /> Acceso exclusivo para usuarios autorizados</p>
        </div>
      </section>
    </main>
  )
}

function Dashboard({ session, onLogout }: { session: Session; onLogout: () => void }) {
  const [now] = useState(() => new Date())
  const [activePage, setActivePage] = useState<WorkspacePage>('dashboard')
  const [apiHealth, setApiHealth] = useState<'checking' | 'UP' | 'down'>('checking')
  const [healthRevision, setHealthRevision] = useState(0)
  const [filters, setFilters] = useState<DashboardFilters>(initialFilters)
  const [branches, setBranches] = useState<Branch[]>([])
  const [categories, setCategories] = useState<string[]>([])
  const [filterError, setFilterError] = useState('')
  const [data, setData] = useState<DashboardData | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [updatedAt, setUpdatedAt] = useState<Date | null>(null)
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let active = true
    api.get<{ status: string }>('/health')
      .then(({ data }) => {
        if (active) setApiHealth(data.status === 'UP' ? 'UP' : 'down')
      })
      .catch(() => {
        if (active) setApiHealth('down')
      })
    return () => { active = false }
  }, [healthRevision])

  useEffect(() => {
    let active = true

    async function loadOptions() {
      try {
        const [branchResponse, productResponse] = await Promise.all([
          api.get<Branch[]>('/sucursales'),
          api.get<Product[]>('/productos', { params: { activo: true } }),
        ])
        if (!active) return

        setBranches(branchResponse.data)
        setCategories([...new Set(productResponse.data.map((product) => product.category).filter(Boolean))].sort())
      } catch (requestError) {
        if (active) setFilterError(apiErrorMessage(requestError))
      }
    }

    void loadOptions()
    return () => { active = false }
  }, [])

  useEffect(() => {
    if (activePage !== 'dashboard') return
    let active = true
    const controller = new AbortController()
    const params = {
      desde: filters.desde,
      hasta: filters.hasta,
      ...(filters.sucursalId ? { sucursalId: filters.sucursalId } : {}),
      ...(filters.categoria ? { categoria: filters.categoria } : {}),
    }

    async function loadDashboard() {
      setLoading(true)
      setError('')

      try {
        const [kpis, branchesChart, dailyChart, productsChart] = await Promise.all([
          api.get<DashboardKpisResponse>('/dashboard/kpis', { params, signal: controller.signal }),
          api.get<DashboardData['branchSales']>('/dashboard/graficos/ventas-sucursal', { params, signal: controller.signal }),
          api.get<DashboardData['dailySales']>('/dashboard/graficos/ventas-diarias', { params, signal: controller.signal }),
          api.get<DashboardData['topProducts']>('/dashboard/graficos/top-productos', { params, signal: controller.signal }),
        ])

        if (!active) return
        setData({
          kpis: kpis.data,
          branchSales: branchesChart.data,
          dailySales: dailyChart.data,
          topProducts: productsChart.data,
        })
        setUpdatedAt(new Date())
      } catch (requestError) {
        if (active && !axios.isCancel(requestError)) {
          setError(apiErrorMessage(requestError))
          if (axios.isAxiosError(requestError) && requestError.response?.status === 401) onLogout()
        }
      } finally {
        if (active) setLoading(false)
      }
    }

    void loadDashboard()
    return () => {
      active = false
      controller.abort()
    }
  }, [activePage, filters, onLogout, reloadKey])

  const displayName = useMemo(() => session.email.split('@')[0].replace(/[._-]/g, ' '), [session.email])

  function updateFilter(key: keyof DashboardFilters, value: string) {
    setFilters((current) => ({ ...current, [key]: value }))
  }

  const greeting = now.getHours() < 12 ? 'Buenos días' : 'Buenas tardes'

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <a className="brand sidebar-brand" href="/" aria-label="SuperAndes, inicio">
          <span className="brand-mark"><Store size={21} strokeWidth={2.2} /></span>
          <span>Super<span>Andes</span></span>
        </a>

        <div className="sidebar-label">MENÚ PRINCIPAL</div>
        <nav className="side-nav" aria-label="Navegación principal">
          <div className="nav-section-label">RESUMEN</div>
          <NavButton page="dashboard" activePage={activePage} onSelect={setActivePage} icon={BarChart3} label="Dashboard" />
          <div className="nav-section-label">CATÁLOGO Y SCM</div>
          <NavButton page="products" activePage={activePage} onSelect={setActivePage} icon={Boxes} label="Productos" />
          <NavButton page="suppliers" activePage={activePage} onSelect={setActivePage} icon={Truck} label="Proveedores" />
          <NavButton page="inventory" activePage={activePage} onSelect={setActivePage} icon={PackageCheck} label="Inventario" />
          <NavButton page="orders" activePage={activePage} onSelect={setActivePage} icon={ClipboardList} label="Pedidos de compra" />
          <div className="nav-section-label">OPERACIÓN</div>
          <NavButton page="sales" activePage={activePage} onSelect={setActivePage} icon={CreditCard} label="Ventas" />
          <NavButton page="customers" activePage={activePage} onSelect={setActivePage} icon={Users} label="Clientes" />
          <div className="nav-section-label">ANÁLISIS</div>
          <NavButton page="agents" activePage={activePage} onSelect={setActivePage} icon={Sparkles} label="Asistentes IA" />
          <NavButton page="reports" activePage={activePage} onSelect={setActivePage} icon={FileText} label="Reportes" />
        </nav>

        <div className="sidebar-bottom">
          <div className="sidebar-tip">
            <span className="tip-icon"><Leaf size={16} /></span>
            <p><strong>Un negocio más fresco</strong><br />Datos claros para mejores decisiones.</p>
          </div>
          <button className="profile-button" type="button" onClick={onLogout} title="Cerrar sesión">
            <span className="avatar">{session.email.slice(0, 1).toUpperCase()}</span>
            <span className="profile-copy"><strong>{displayName}</strong><small>{session.roles[0] ?? 'Usuario'}</small></span>
            <LogOut size={17} />
          </button>
        </div>
      </aside>

      <main className="main-content" id="dashboard">
        <header className="topbar">
          <div className="breadcrumb"><span>SuperAndes</span><span>/</span><strong>{PAGE_TITLES[activePage]}</strong></div>
          <div className="topbar-actions">
            <button className={`live-status health-check ${apiHealth === 'down' ? 'status-offline' : ''}`} type="button" onClick={() => { setApiHealth('checking'); setHealthRevision((current) => current + 1) }} title="Volver a comprobar el estado del backend" aria-label="Comprobar el estado del backend">
              <span /> {apiHealth === 'checking' ? 'Verificando API' : apiHealth === 'UP' ? 'API disponible' : 'API sin conexión'}
            </button>
            <span className="topbar-divider" />
            <button className="topbar-user" type="button" onClick={onLogout}>
              <span className="avatar avatar-small">{session.email.slice(0, 1).toUpperCase()}</span>
              <span>{displayName}</span>
              <ChevronDown size={15} />
            </button>
          </div>
        </header>

        <div className="page-content">
          {activePage === 'dashboard' ? <>
          <section className="welcome-row">
            <div>
              <span className="eyebrow"><span className="eyebrow-leaf"><Leaf size={14} /></span> TU RESUMEN DE NEGOCIO</span>
              <h1>{greeting}, {displayName.split(' ')[0]} <span className="wave">✦</span></h1>
              <p className="welcome-subtitle">Así se mueve SuperAndes. Aquí tienes el panorama de tus sucursales.</p>
            </div>
            <div className="date-stamp"><CalendarDays size={16} /><span>{new Intl.DateTimeFormat('es-CO', { dateStyle: 'long' }).format(now)}</span></div>
          </section>

          <section className="hero-banner">
            <div className="hero-copy">
              <span className="hero-kicker"><span /> INDICADORES DEL PERIODO</span>
              <h2>Decisiones más frescas,<br />negocio más fuerte.</h2>
              <p>Revisa ventas, productos y rendimiento de tus sucursales en un solo lugar.</p>
            </div>
            <div className="hero-orbit hero-orbit-one" />
            <div className="hero-orbit hero-orbit-two" />
            <div className="hero-art" aria-hidden="true">
              <span className="hero-leaf leaf-one">✦</span>
              <span className="hero-fruit fruit-one">●</span>
              <span className="hero-fruit fruit-two">●</span>
              <span className="hero-leaf leaf-two">✳</span>
              <div className="hero-stat"><span className="stat-icon"><ShoppingBasket size={17} /></span><span><strong>Gestión integral</strong><small>Todo conectado</small></span><CheckCircle2 size={17} /></div>
            </div>
            <div className="hero-sun" aria-hidden="true" />
          </section>

          <section className="filter-toolbar" aria-label="Filtros del dashboard">
            <div className="filter-heading"><span className="filter-icon"><Search size={17} /></span><span><strong>Vista del negocio</strong><small>Personaliza el periodo y alcance</small></span></div>
            <div className="filter-controls">
              <label className="filter-control"><span>Desde</span><input type="date" value={filters.desde} max={filters.hasta} onChange={(event) => updateFilter('desde', event.target.value)} /></label>
              <label className="filter-control"><span>Hasta</span><input type="date" value={filters.hasta} min={filters.desde} onChange={(event) => updateFilter('hasta', event.target.value)} /></label>
              <label className="filter-control"><span>Sucursal</span><select value={filters.sucursalId} onChange={(event) => updateFilter('sucursalId', event.target.value)}><option value="">Todas las sucursales</option>{branches.map((branch) => <option key={branch.id} value={branch.id}>{branch.name}</option>)}</select></label>
              <label className="filter-control"><span>Categoría</span><select value={filters.categoria} onChange={(event) => updateFilter('categoria', event.target.value)}><option value="">Todas las categorías</option>{categories.map((category) => <option key={category} value={category}>{category}</option>)}</select></label>
            </div>
          </section>
          {filterError && <p className="inline-warning" role="status">{filterError}</p>}

          <section className="section-heading">
            <div><h2>Indicadores clave</h2><p>Una mirada rápida al rendimiento del negocio</p></div>
            {updatedAt && <span className="updated-label">Actualizado {updatedAt.toLocaleTimeString('es-CO', { hour: '2-digit', minute: '2-digit' })}</span>}
          </section>

          {error && <div className="error-banner" role="alert"><AlertTriangle size={18} /><span>{error}</span><button type="button" onClick={() => setReloadKey((current) => current + 1)}>Reintentar</button></div>}

          {loading && !data ? (
            <div className="kpi-grid" aria-label="Cargando indicadores">{Array.from({ length: 8 }, (_, index) => <div className="skeleton-card" key={index}><span /><span /><span /></div>)}</div>
          ) : data ? (
            <KpiGrid metrics={data.kpis.kpis} />
          ) : null}

          <section className="section-heading charts-heading">
            <div><h2>Así se mueve tu negocio</h2><p>Tendencias y resultados del periodo seleccionado</p></div>
            <span className="chart-period"><CalendarDays size={14} /> {filters.desde} — {filters.hasta}</span>
          </section>

          {data && (
            <Suspense fallback={<div className="charts-grid"><div className="chart-card chart-wide chart-skeleton"><span /><span /></div><div className="chart-card chart-skeleton"><span /><span /></div><div className="chart-card chart-skeleton"><span /><span /></div></div>}>
              <LazyDashboardCharts data={data} />
            </Suspense>
          )}

          <footer className="page-footer"><span>SuperAndes · Gestión inteligente para crecer</span><span>{updatedAt ? 'Datos conectados al sistema' : 'Esperando datos del sistema'}</span></footer>
          </> : <Operations page={activePage} roles={session.roles} />}
        </div>
      </main>
    </div>
  )
}

function KpiGrid({ metrics }: { metrics: KpiMetric[] }) {
  return (
    <div className="kpi-grid">
      {metrics.map((metric, index) => {
        const Icon = KPI_ICONS[metric.key] ?? BarChart3
        const tone = KPI_TONES[metric.key] ?? 'green'
        return (
          <article className="kpi-card" key={metric.key}>
            <div className="kpi-card-top"><span className={`kpi-icon ${tone}`}><Icon size={18} /></span><span className="kpi-number">{String(index + 1).padStart(2, '0')}</span></div>
            <p className="kpi-name">{metric.name}</p>
            <strong className="kpi-value">{formatKpi(metric)}</strong>
            <details className="kpi-details">
              <summary><CircleHelp size={14} /> Ver ficha del indicador</summary>
              <div className="kpi-detail-content"><p>{metric.definition}</p><p><strong>Fórmula:</strong> {metric.formula}</p><p><strong>Periodo:</strong> {metric.period}</p><p><strong>Fuente:</strong> {metric.source}</p><p className="kpi-interpretation">{metric.interpretation}</p></div>
            </details>
          </article>
        )
      })}
    </div>
  )
}

function NavButton({
  page,
  activePage,
  onSelect,
  icon: Icon,
  label,
}: {
  page: WorkspacePage
  activePage: WorkspacePage
  onSelect: (page: WorkspacePage) => void
  icon: typeof BarChart3
  label: string
}) {
  const active = page === activePage
  return (
    <button className={`nav-item ${active ? 'active' : ''}`} type="button" onClick={() => onSelect(page)} aria-current={active ? 'page' : undefined} title={label}>
      <Icon size={18} /><span>{label}</span>{active && <span className="nav-active-dot" />}
    </button>
  )
}

const KPI_ICONS: Record<string, typeof BarChart3> = {
  VENTAS_TOTALES: BarChart3,
  TICKET_PROMEDIO: ShoppingBasket,
  MARGEN_BRUTO: ArrowUpRight,
  NIVEL_AGOTAMIENTO: AlertTriangle,
  BAJA_ROTACION: ArrowDownRight,
  CUMPLIMIENTO_PEDIDOS: ClipboardList,
  CLIENTES_RECURRENTES: Users,
  ROTACION_INVENTARIO: PackageCheck,
}

const KPI_TONES: Record<string, string> = {
  VENTAS_TOTALES: 'gold',
  TICKET_PROMEDIO: 'green',
  MARGEN_BRUTO: 'mint',
  NIVEL_AGOTAMIENTO: 'rose',
  BAJA_ROTACION: 'amber',
  CUMPLIMIENTO_PEDIDOS: 'blue',
  CLIENTES_RECURRENTES: 'violet',
  ROTACION_INVENTARIO: 'green',
}

export default App
