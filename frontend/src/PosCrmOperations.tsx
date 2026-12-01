import { useState, type FormEvent } from 'react'
import { api } from './api'
import {
  formatDate,
  formatMoney,
  useApiList,
  useMutation,
} from './operationsShared'
import type { Branch, Customer, Product, SaleDetail, SaleSummary } from './operationsShared'
import { DataTable, ModuleFrame, MutationFeedback } from './operationUi'
import type { TableColumn } from './operationUi'

function SalesPage({ canCreate }: { canCreate: boolean }) {
  const [filters, setFilters] = useState({ desde: '', hasta: '', sucursalId: '', clienteId: '' })
  const params = {
    ...(filters.desde ? { desde: filters.desde } : {}),
    ...(filters.hasta ? { hasta: filters.hasta } : {}),
    ...(filters.sucursalId ? { sucursalId: Number(filters.sucursalId) } : {}),
    ...(filters.clienteId ? { clienteId: Number(filters.clienteId) } : {}),
  }
  const sales = useApiList<SaleSummary>('/ventas', params)
  const branches = useApiList<Branch>('/sucursales')
  const customers = useApiList<Customer>('/clientes')
  const products = useApiList<Product>('/productos', { activo: true })
  const mutation = useMutation()
  const [detail, setDetail] = useState<SaleDetail | null>(null)
  const [form, setForm] = useState({ branchId: '', customerId: '' })
  const [items, setItems] = useState([{ productId: '', quantity: '1' }])

  function updateItem(index: number, key: 'productId' | 'quantity', value: string) {
    setItems((current) => current.map((item, currentIndex) => currentIndex === index ? { ...item, [key]: value } : item))
  }

  async function createSale(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const body = {
      branchId: Number(form.branchId),
      ...(form.customerId ? { customerId: Number(form.customerId) } : {}),
      items: items.map((item) => ({ productId: Number(item.productId), quantity: Number(item.quantity) })),
    }
    const saved = await mutation.run(() => api.post('/ventas', body), 'Venta registrada correctamente.')
    if (saved) {
      setForm({ branchId: '', customerId: '' })
      setItems([{ productId: '', quantity: '1' }])
      sales.reload()
    }
  }

  async function openDetail(id: number) {
    mutation.clear()
    try {
      const { data } = await api.get<SaleDetail>(`/ventas/${id}`)
      setDetail(data)
    } catch (error) {
      await mutation.run(() => Promise.reject(error))
    }
  }

  const columns: TableColumn<SaleSummary>[] = [
    { title: 'Venta', render: (item) => `#${item.id}` },
    { title: 'Fecha', render: (item) => formatDate(item.date) },
    { title: 'Sucursal', render: (item) => item.branchName },
    { title: 'Cliente', render: (item) => item.customerName ?? 'Venta sin cliente' },
    { title: 'Total', render: (item) => <strong>{formatMoney(item.total)}</strong> },
    { title: 'Acciones', render: (item) => <button className="module-button module-button-quiet" type="button" onClick={() => void openDetail(item.id)}>Ver detalle</button> },
  ]

  return (
    <ModuleFrame title="Ventas" description="Registra ventas transaccionales y consulta su historial y detalle.">
      {canCreate && <section className="module-card">
        <h2>Registrar venta</h2>
        <p className="module-hint">El precio se toma del catálogo y el backend valida el stock disponible antes de confirmar la operación.</p>
        <form className="module-form module-form-grid" onSubmit={(event) => void createSale(event)}>
          <label className="module-field">Sucursal<select value={form.branchId} onChange={(event) => setForm((current) => ({ ...current, branchId: event.target.value }))} required><option value="">Selecciona una sucursal</option>{branches.items.map((branch) => <option key={branch.id} value={branch.id}>{branch.name}</option>)}</select></label>
          <label className="module-field">Cliente (opcional)<select value={form.customerId} onChange={(event) => setForm((current) => ({ ...current, customerId: event.target.value }))}><option value="">Venta sin cliente</option>{customers.items.map((customer) => <option key={customer.id} value={customer.id}>{customer.name} · {customer.document}</option>)}</select></label>
          <div className="order-items">
            <div className="module-card-heading"><h3>Productos</h3><button className="module-button module-button-quiet" type="button" onClick={() => setItems((current) => [...current, { productId: '', quantity: '1' }])}>Añadir producto</button></div>
            {items.map((item, index) => <div className="order-item-row" key={index}>
              <label className="module-field">Producto<select value={item.productId} onChange={(event) => updateItem(index, 'productId', event.target.value)} required><option value="">Selecciona un producto</option>{products.items.map((product) => <option key={product.id} value={product.id}>{product.name} · {formatMoney(product.price)}</option>)}</select></label>
              <label className="module-field">Cantidad<input type="number" min="1" step="1" value={item.quantity} onChange={(event) => updateItem(index, 'quantity', event.target.value)} required /></label>
              {items.length > 1 && <button className="module-button module-button-danger" type="button" onClick={() => setItems((current) => current.filter((_, currentIndex) => currentIndex !== index))}>Quitar</button>}
            </div>)}
          </div>
          <div className="module-actions form-actions"><button className="module-button module-button-primary" type="submit">Confirmar venta</button></div>
        </form>
        {branches.error && <p className="module-error" role="alert">{branches.error}</p>}
        {customers.error && <p className="module-error" role="alert">{customers.error}</p>}
        {products.error && <p className="module-error" role="alert">{products.error}</p>}
        <MutationFeedback {...mutation} />
      </section>}
      {detail && <section className="module-card detail-card">
        <div className="module-card-heading"><h2>Venta #{detail.id}</h2><button className="module-button module-button-quiet" type="button" onClick={() => setDetail(null)}>Cerrar</button></div>
        <p>{formatDate(detail.date)} · {detail.branchName} · {detail.customerName ?? 'Sin cliente'} · Total <strong>{formatMoney(detail.total)}</strong></p>
        <div className="detail-items">{detail.items.map((item) => <div key={item.id}><span>{item.productName} × {item.quantity}</span><span>{formatMoney(item.subtotal)}</span></div>)}</div>
      </section>}
      <section className="module-card">
        <div className="module-card-heading"><h2>Historial de ventas</h2><div className="module-filters">
          <label className="module-field compact-field">Desde<input type="date" max={filters.hasta || undefined} value={filters.desde} onChange={(event) => setFilters((current) => ({ ...current, desde: event.target.value }))} /></label>
          <label className="module-field compact-field">Hasta<input type="date" min={filters.desde || undefined} value={filters.hasta} onChange={(event) => setFilters((current) => ({ ...current, hasta: event.target.value }))} /></label>
          <label className="module-field compact-field">Sucursal<select value={filters.sucursalId} onChange={(event) => setFilters((current) => ({ ...current, sucursalId: event.target.value }))}><option value="">Todas</option>{branches.items.map((branch) => <option key={branch.id} value={branch.id}>{branch.name}</option>)}</select></label>
          <label className="module-field compact-field">Cliente<select value={filters.clienteId} onChange={(event) => setFilters((current) => ({ ...current, clienteId: event.target.value }))}><option value="">Todos</option>{customers.items.map((customer) => <option key={customer.id} value={customer.id}>{customer.name}</option>)}</select></label>
        </div></div>
        <MutationFeedback {...mutation} />
        <DataTable columns={columns} rows={sales.items} rowKey={(item) => item.id} loading={sales.loading} error={sales.error} onRetry={sales.reload} emptyText="No se encontraron ventas en ese periodo." />
      </section>
    </ModuleFrame>
  )
}

function CustomersPage({ canCreate }: { canCreate: boolean }) {
  const [document, setDocument] = useState('')
  const list = useApiList<Customer>('/clientes', document.trim() ? { documento: document.trim() } : {})
  const mutation = useMutation()
  const [selected, setSelected] = useState<Customer | null>(null)
  const [purchases, setPurchases] = useState<SaleSummary[]>([])
  const [loadingPurchases, setLoadingPurchases] = useState(false)
  const [form, setForm] = useState({ name: '', document: '', email: '' })

  async function createCustomer(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const saved = await mutation.run(() => api.post('/clientes', form), 'Cliente creado correctamente.')
    if (saved) {
      setForm({ name: '', document: '', email: '' })
      list.reload()
    }
  }

  async function openCustomer(id: number) {
    mutation.clear()
    setPurchases([])
    setLoadingPurchases(true)
    try {
      const [customerResponse, purchaseResponse] = await Promise.all([
        api.get<Customer>(`/clientes/${id}`),
        api.get<SaleSummary[]>(`/clientes/${id}/compras`),
      ])
      setSelected(customerResponse.data)
      setPurchases(purchaseResponse.data)
    } catch (error) {
      await mutation.run(() => Promise.reject(error))
    } finally {
      setLoadingPurchases(false)
    }
  }

  const columns: TableColumn<Customer>[] = [
    { title: 'Cliente', render: (item) => <strong>{item.name}</strong> },
    { title: 'Documento', render: (item) => item.document },
    { title: 'Correo', render: (item) => item.email },
    { title: 'Registrado', render: (item) => formatDate(item.registeredAt) },
    { title: 'Acciones', render: (item) => <button className="module-button module-button-quiet" type="button" onClick={() => void openCustomer(item.id)}>Detalle y compras</button> },
  ]

  return (
    <ModuleFrame title="Clientes" description="Consulta clientes y su historial de compras; registra nuevos clientes para el CRM.">
      {canCreate && <section className="module-card">
        <h2>Registrar cliente</h2>
        <form className="module-form module-form-grid" onSubmit={(event) => void createCustomer(event)}>
          <label className="module-field">Nombre completo<input value={form.name} onChange={(event) => setForm((current) => ({ ...current, name: event.target.value }))} maxLength={150} required /></label>
          <label className="module-field">Documento<input value={form.document} onChange={(event) => setForm((current) => ({ ...current, document: event.target.value }))} maxLength={50} required /></label>
          <label className="module-field">Correo electrónico<input type="email" value={form.email} onChange={(event) => setForm((current) => ({ ...current, email: event.target.value }))} maxLength={150} required /></label>
          <div className="module-actions form-actions"><button className="module-button module-button-primary" type="submit">Crear cliente</button></div>
        </form>
        <MutationFeedback {...mutation} />
      </section>}
      {selected && <section className="module-card detail-card">
        <div className="module-card-heading"><h2>{selected.name}</h2><button className="module-button module-button-quiet" type="button" onClick={() => setSelected(null)}>Cerrar</button></div>
        <p>{selected.document} · {selected.email} · Registrado {formatDate(selected.registeredAt)}</p>
        <h3>Historial de compras {loadingPurchases && '· Cargando…'}</h3>
        {!loadingPurchases && purchases.length === 0 ? <p className="module-state">Este cliente todavía no tiene compras registradas.</p> : <div className="detail-items">{purchases.map((sale) => <div key={sale.id}><span>Venta #{sale.id} · {formatDate(sale.date)} · {sale.branchName}</span><strong>{formatMoney(sale.total)}</strong></div>)}</div>}
      </section>}
      <section className="module-card">
        <div className="module-card-heading"><h2>Directorio de clientes</h2><label className="module-field compact-field">Buscar por documento<input value={document} onChange={(event) => setDocument(event.target.value)} placeholder="Escribe el documento" /></label></div>
        <MutationFeedback {...mutation} />
        <DataTable columns={columns} rows={list.items} rowKey={(item) => item.id} loading={list.loading} error={list.error} onRetry={list.reload} emptyText="No se encontraron clientes." />
      </section>
    </ModuleFrame>
  )
}

export default function PosCrmOperations({ page, roles }: { page: 'sales' | 'customers'; roles: string[] }) {
  const canCreate = roles.includes('ADMIN') || roles.includes('GERENTE')
  return page === 'sales' ? <SalesPage canCreate={canCreate} /> : <CustomersPage canCreate={canCreate} />
}
