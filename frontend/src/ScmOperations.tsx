import { useState, type FormEvent } from 'react'
import { api } from './api'
import {
  formatDate,
  formatMoney,
  todayPlusDays,
  useApiList,
  useMutation,
  downloadCsv,
} from './operationsShared'
import type {
  InventoryAdjustment,
  InventoryItem,
  Product,
  PurchaseOrder,
  PurchaseOrderItem,
  Supplier,
} from './operationsShared'
import { DataTable, ModuleFrame, MutationFeedback } from './operationUi'
import type { TableColumn } from './operationUi'

function SuppliersPage({ canAdmin }: { canAdmin: boolean }) {
  const [activeFilter, setActiveFilter] = useState('all')
  const params: Record<string, boolean> = activeFilter === 'all' ? {} : { activo: activeFilter === 'active' }
  const list = useApiList<Supplier>('/proveedores', params)
  const mutation = useMutation()
  const [selected, setSelected] = useState<Supplier | null>(null)
  const [editingId, setEditingId] = useState<number | null>(null)
  const [name, setName] = useState('')
  const [contact, setContact] = useState('')

  function resetForm() {
    setEditingId(null)
    setName('')
    setContact('')
    mutation.clear()
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const body = { name, contact }
    const saved = await mutation.run(
      () => editingId === null ? api.post('/proveedores', body) : api.put(`/proveedores/${editingId}`, body),
      editingId === null ? 'Proveedor creado correctamente.' : 'Proveedor actualizado correctamente.',
    )
    if (saved) {
      resetForm()
      list.reload()
    }
  }

  async function showDetails(id: number) {
    mutation.clear()
    try {
      const { data } = await api.get<Supplier>(`/proveedores/${id}`)
      setSelected(data)
    } catch (error) {
      mutation.run(() => Promise.reject(error))
    }
  }

  async function deactivate(supplier: Supplier) {
    if (!window.confirm(`¿Desactivar a ${supplier.name}?`)) return
    const saved = await mutation.run(() => api.patch(`/proveedores/${supplier.id}/desactivar`), 'Proveedor desactivado.')
    if (saved) list.reload()
  }

  const columns: TableColumn<Supplier>[] = [
    { title: 'Proveedor', render: (item) => item.name },
    { title: 'Contacto', render: (item) => item.contact },
    { title: 'Estado', render: (item) => <span className={`status-pill ${item.active ? 'status-good' : 'status-muted'}`}>{item.active ? 'Activo' : 'Inactivo'}</span> },
    { title: 'Acciones', render: (item) => <div className="module-actions">
      <button className="module-button module-button-quiet" type="button" onClick={() => void showDetails(item.id)}>Detalle</button>
      {canAdmin && <>
        <button className="module-button module-button-quiet" type="button" onClick={() => { setEditingId(item.id); setName(item.name); setContact(item.contact); mutation.clear() }}>Editar</button>
        {item.active && <button className="module-button module-button-danger" type="button" onClick={() => void deactivate(item)}>Desactivar</button>}
      </>}
    </div> },
  ]

  return (
    <ModuleFrame title="Proveedores" description="Consulta proveedores y administra el catálogo según tus permisos.">
      {canAdmin && <section className="module-card">
        <h2>{editingId === null ? 'Nuevo proveedor' : `Editar proveedor #${editingId}`}</h2>
        <form className="module-form" onSubmit={(event) => void submit(event)}>
          <label className="module-field">Nombre o razón social<input value={name} onChange={(event) => setName(event.target.value)} maxLength={150} required /></label>
          <label className="module-field">Contacto<input value={contact} onChange={(event) => setContact(event.target.value)} maxLength={200} required /></label>
          <div className="module-actions"><button className="module-button module-button-primary" type="submit">{editingId === null ? 'Crear proveedor' : 'Guardar cambios'}</button>{editingId !== null && <button className="module-button" type="button" onClick={resetForm}>Cancelar edición</button>}</div>
        </form>
      </section>}
      {selected && <section className="module-card detail-card"><h2>Proveedor #{selected.id}</h2><p><strong>{selected.name}</strong> · {selected.contact} · {selected.active ? 'Activo' : 'Inactivo'}</p><button className="module-button module-button-quiet" type="button" onClick={() => setSelected(null)}>Cerrar detalle</button></section>}
      <section className="module-card">
        <div className="module-card-heading"><h2>Directorio</h2><label className="module-field compact-field">Estado<select value={activeFilter} onChange={(event) => setActiveFilter(event.target.value)}><option value="all">Todos</option><option value="active">Activos</option><option value="inactive">Inactivos</option></select></label></div>
        <MutationFeedback {...mutation} />
        <DataTable columns={columns} rows={list.items} rowKey={(item) => item.id} loading={list.loading} error={list.error} onRetry={list.reload} emptyText="No se encontraron proveedores." />
      </section>
    </ModuleFrame>
  )
}

function ProductsPage({ canAdmin }: { canAdmin: boolean }) {
  const [activeFilter, setActiveFilter] = useState('true')
  const [supplierFilter, setSupplierFilter] = useState('')
  const [categoryFilter, setCategoryFilter] = useState('')
  const params = {
    ...(activeFilter !== 'all' ? { activo: activeFilter === 'true' } : {}),
    ...(supplierFilter ? { proveedorId: Number(supplierFilter) } : {}),
    ...(categoryFilter.trim() ? { categoria: categoryFilter.trim() } : {}),
  }
  const list = useApiList<Product>('/productos', params)
  const suppliers = useApiList<Supplier>('/proveedores', { activo: true })
  const mutation = useMutation()
  const [selected, setSelected] = useState<Product | null>(null)
  const [editingId, setEditingId] = useState<number | null>(null)
  const [form, setForm] = useState({ name: '', category: '', cost: '', price: '', minStock: '', supplierId: '' })
  const setField = (key: keyof typeof form, value: string) => setForm((current) => ({ ...current, [key]: value }))

  function resetForm() {
    setEditingId(null)
    setForm({ name: '', category: '', cost: '', price: '', minStock: '', supplierId: '' })
    mutation.clear()
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const body = { ...form, cost: Number(form.cost), price: Number(form.price), minStock: Number(form.minStock), supplierId: Number(form.supplierId) }
    const saved = await mutation.run(
      () => editingId === null ? api.post('/productos', body) : api.put(`/productos/${editingId}`, body),
      editingId === null ? 'Producto creado correctamente.' : 'Producto actualizado correctamente.',
    )
    if (saved) {
      resetForm()
      list.reload()
    }
  }

  async function showDetails(id: number) {
    mutation.clear()
    try {
      const { data } = await api.get<Product>(`/productos/${id}`)
      setSelected(data)
    } catch (error) {
      mutation.run(() => Promise.reject(error))
    }
  }

  async function deactivate(product: Product) {
    if (!window.confirm(`¿Desactivar ${product.name}?`)) return
    const saved = await mutation.run(() => api.patch(`/productos/${product.id}/desactivar`), 'Producto desactivado.')
    if (saved) list.reload()
  }

  const columns: TableColumn<Product>[] = [
    { title: 'Producto', render: (item) => <><strong>{item.name}</strong><small className="cell-subtitle">{item.category}</small></> },
    { title: 'Precio', render: (item) => formatMoney(item.price) },
    { title: 'Mínimo', render: (item) => item.minStock },
    { title: 'Proveedor', render: (item) => item.supplierName },
    { title: 'Estado', render: (item) => <span className={`status-pill ${item.active ? 'status-good' : 'status-muted'}`}>{item.active ? 'Activo' : 'Inactivo'}</span> },
    { title: 'Acciones', render: (item) => <div className="module-actions">
      <button className="module-button module-button-quiet" type="button" onClick={() => void showDetails(item.id)}>Detalle</button>
      {canAdmin && <>
        <button className="module-button module-button-quiet" type="button" onClick={() => { setEditingId(item.id); setForm({ name: item.name, category: item.category, cost: String(item.cost), price: String(item.price), minStock: String(item.minStock), supplierId: String(item.supplierId) }); mutation.clear() }}>Editar</button>
        {item.active && <button className="module-button module-button-danger" type="button" onClick={() => void deactivate(item)}>Desactivar</button>}
      </>}
    </div> },
  ]

  return (
    <ModuleFrame title="Productos" description="Gestiona el catálogo, sus precios, proveedores y niveles mínimos de stock.">
      {canAdmin && <section className="module-card">
        <h2>{editingId === null ? 'Nuevo producto' : `Editar producto #${editingId}`}</h2>
        <form className="module-form module-form-grid" onSubmit={(event) => void submit(event)}>
          <label className="module-field">Nombre<input value={form.name} onChange={(event) => setField('name', event.target.value)} maxLength={150} required /></label>
          <label className="module-field">Categoría<input value={form.category} onChange={(event) => setField('category', event.target.value)} maxLength={100} required /></label>
          <label className="module-field">Costo (COP)<input type="number" min="0" step="0.01" value={form.cost} onChange={(event) => setField('cost', event.target.value)} required /></label>
          <label className="module-field">Precio (COP)<input type="number" min="0.01" step="0.01" value={form.price} onChange={(event) => setField('price', event.target.value)} required /></label>
          <label className="module-field">Stock mínimo<input type="number" min="0" step="1" value={form.minStock} onChange={(event) => setField('minStock', event.target.value)} required /></label>
          <label className="module-field">Proveedor<select value={form.supplierId} onChange={(event) => setField('supplierId', event.target.value)} required><option value="">Selecciona un proveedor</option>{suppliers.items.map((supplier) => <option key={supplier.id} value={supplier.id}>{supplier.name}</option>)}</select></label>
          <div className="module-actions form-actions"><button className="module-button module-button-primary" type="submit">{editingId === null ? 'Crear producto' : 'Guardar cambios'}</button>{editingId !== null && <button className="module-button" type="button" onClick={resetForm}>Cancelar edición</button>}</div>
        </form>
        {suppliers.error && <p className="module-error" role="alert">{suppliers.error}</p>}
      </section>}
      {selected && <section className="module-card detail-card"><h2>{selected.name}</h2><p>{selected.category} · Costo {formatMoney(selected.cost)} · Precio {formatMoney(selected.price)} · Stock mínimo {selected.minStock} · {selected.supplierName}</p><button className="module-button module-button-quiet" type="button" onClick={() => setSelected(null)}>Cerrar detalle</button></section>}
      <section className="module-card">
        <div className="module-card-heading"><h2>Catálogo</h2><div className="module-filters">
          <label className="module-field compact-field">Estado<select value={activeFilter} onChange={(event) => setActiveFilter(event.target.value)}><option value="true">Activos</option><option value="false">Inactivos</option><option value="all">Todos</option></select></label>
          <label className="module-field compact-field">Proveedor<select value={supplierFilter} onChange={(event) => setSupplierFilter(event.target.value)}><option value="">Todos</option>{suppliers.items.map((supplier) => <option key={supplier.id} value={supplier.id}>{supplier.name}</option>)}</select></label>
          <label className="module-field compact-field">Categoría<input value={categoryFilter} onChange={(event) => setCategoryFilter(event.target.value)} placeholder="Filtrar categoría" /></label>
        </div></div>
        <MutationFeedback {...mutation} />
        <DataTable columns={columns} rows={list.items} rowKey={(item) => item.id} loading={list.loading} error={list.error} onRetry={list.reload} emptyText="No se encontraron productos." />
      </section>
    </ModuleFrame>
  )
}

function InventoryPage({ canManage }: { canManage: boolean }) {
  const [branchId, setBranchId] = useState('')
  const [productId, setProductId] = useState('')
  const [belowMinimum, setBelowMinimum] = useState('')
  const inventoryParams = {
    ...(branchId ? { sucursalId: Number(branchId) } : {}),
    ...(productId ? { productoId: Number(productId) } : {}),
    ...(belowMinimum ? { bajoMinimo: belowMinimum === 'true' } : {}),
  }
  const adjustmentParams = {
    ...(branchId ? { sucursalId: Number(branchId) } : {}),
    ...(productId ? { productoId: Number(productId) } : {}),
  }
  const inventory = useApiList<InventoryItem>('/inventario', inventoryParams)
  const adjustments = useApiList<InventoryAdjustment>('/inventario/ajustes', adjustmentParams)
  const branches = useApiList<{ id: number; name: string }>('/sucursales')
  const products = useApiList<Product>('/productos', { activo: true })
  const mutation = useMutation()
  const [adjustment, setAdjustment] = useState({ productId: '', branchId: '', delta: '', reason: '' })
  const setField = (key: keyof typeof adjustment, value: string) => setAdjustment((current) => ({ ...current, [key]: value }))

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const saved = await mutation.run(() => api.post('/inventario/ajustes', {
      productId: Number(adjustment.productId),
      branchId: Number(adjustment.branchId),
      delta: Number(adjustment.delta),
      reason: adjustment.reason,
    }), 'Ajuste de inventario registrado.')
    if (saved) {
      setAdjustment({ productId: '', branchId: '', delta: '', reason: '' })
      inventory.reload()
      adjustments.reload()
    }
  }

  const inventoryColumns: TableColumn<InventoryItem>[] = [
    { title: 'Producto', render: (item) => <><strong>{item.productName}</strong><small className="cell-subtitle">{item.category}</small></> },
    { title: 'Sucursal', render: (item) => item.branchName },
    { title: 'Stock', render: (item) => <span className={item.belowMinimum ? 'stock-critical' : ''}>{item.quantity}</span> },
    { title: 'Mínimo', render: (item) => item.minStock },
    { title: 'Estado', render: (item) => <span className={`status-pill ${item.belowMinimum ? 'status-warn' : 'status-good'}`}>{item.belowMinimum ? 'Bajo mínimo' : 'Normal'}</span> },
  ]
  const adjustmentColumns: TableColumn<InventoryAdjustment>[] = [
    { title: 'Fecha', render: (item) => formatDate(item.date) },
    { title: 'Producto', render: (item) => item.productName },
    { title: 'Sucursal', render: (item) => item.branchName },
    { title: 'Variación', render: (item) => <strong className={item.delta < 0 ? 'stock-critical' : ''}>{item.delta > 0 ? `+${item.delta}` : item.delta}</strong> },
    { title: 'Motivo', render: (item) => item.reason },
  ]

  return (
    <ModuleFrame title="Inventario" description="Consulta existencias por producto y sucursal, registra ajustes e inspecciona el historial.">
      {canManage && <section className="module-card">
        <h2>Registrar ajuste manual</h2>
        <p className="module-hint">El backend rechaza cualquier ajuste que deje existencias negativas.</p>
        <form className="module-form module-form-grid" onSubmit={(event) => void submit(event)}>
          <label className="module-field">Producto<select value={adjustment.productId} onChange={(event) => setField('productId', event.target.value)} required><option value="">Selecciona un producto</option>{products.items.map((product) => <option key={product.id} value={product.id}>{product.name}</option>)}</select></label>
          <label className="module-field">Sucursal<select value={adjustment.branchId} onChange={(event) => setField('branchId', event.target.value)} required><option value="">Selecciona una sucursal</option>{branches.items.map((branch) => <option key={branch.id} value={branch.id}>{branch.name}</option>)}</select></label>
          <label className="module-field">Variación (unidades)<input type="number" step="1" value={adjustment.delta} onChange={(event) => setField('delta', event.target.value)} required /></label>
          <label className="module-field">Motivo<input value={adjustment.reason} onChange={(event) => setField('reason', event.target.value)} maxLength={255} required /></label>
          <div className="module-actions form-actions"><button className="module-button module-button-primary" type="submit">Registrar ajuste</button></div>
        </form>
        <MutationFeedback {...mutation} />
      </section>}
      <section className="module-card">
        <div className="module-card-heading"><h2>Existencias</h2><div className="module-filters">
          <label className="module-field compact-field">Sucursal<select value={branchId} onChange={(event) => setBranchId(event.target.value)}><option value="">Todas</option>{branches.items.map((branch) => <option key={branch.id} value={branch.id}>{branch.name}</option>)}</select></label>
          <label className="module-field compact-field">Producto<select value={productId} onChange={(event) => setProductId(event.target.value)}><option value="">Todos</option>{products.items.map((product) => <option key={product.id} value={product.id}>{product.name}</option>)}</select></label>
          <label className="module-field compact-field">Nivel<select value={belowMinimum} onChange={(event) => setBelowMinimum(event.target.value)}><option value="">Todos</option><option value="true">Bajo mínimo</option><option value="false">Normal</option></select></label>
        </div></div>
        <DataTable columns={inventoryColumns} rows={inventory.items} rowKey={(item) => item.id} loading={inventory.loading} error={inventory.error} onRetry={inventory.reload} emptyText="No hay existencias para esos filtros." />
      </section>
      <section className="module-card">
        <div className="module-card-heading"><h2>Historial de ajustes</h2><span className="record-count">{adjustments.items.length} registros</span></div>
        <DataTable columns={adjustmentColumns} rows={adjustments.items} rowKey={(item) => item.id} loading={adjustments.loading} error={adjustments.error} onRetry={adjustments.reload} emptyText="No hay ajustes registrados para esos filtros." />
      </section>
    </ModuleFrame>
  )
}

function PurchaseOrdersPage({ canManage }: { canManage: boolean }) {
  const [status, setStatus] = useState('')
  const [branchId, setBranchId] = useState('')
  const [supplierId, setSupplierId] = useState('')
  const params = {
    ...(status ? { estado: status } : {}),
    ...(branchId ? { sucursalId: Number(branchId) } : {}),
    ...(supplierId ? { proveedorId: Number(supplierId) } : {}),
  }
  const list = useApiList<PurchaseOrder>('/pedidos-compra', params)
  const suppliers = useApiList<Supplier>('/proveedores', { activo: true })
  const branches = useApiList<{ id: number; name: string }>('/sucursales')
  const products = useApiList<Product>('/productos', { activo: true })
  const mutation = useMutation()
  const [detail, setDetail] = useState<PurchaseOrder | null>(null)
  const [items, setItems] = useState([{ productId: '', quantity: '1' }])
  const [form, setForm] = useState({ supplierId: '', branchId: '', promisedDate: todayPlusDays(7) })

  function updateItem(index: number, key: 'productId' | 'quantity', value: string) {
    setItems((current) => current.map((item, currentIndex) => currentIndex === index ? { ...item, [key]: value } : item))
  }

  async function createOrder(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const body = {
      supplierId: Number(form.supplierId),
      branchId: Number(form.branchId),
      promisedDate: form.promisedDate,
      items: items.map((item) => ({ productId: Number(item.productId), quantity: Number(item.quantity) })),
    }
    const saved = await mutation.run(() => api.post('/pedidos-compra', body), 'Pedido creado en estado pendiente.')
    if (saved) {
      setForm({ supplierId: '', branchId: '', promisedDate: todayPlusDays(7) })
      setItems([{ productId: '', quantity: '1' }])
      list.reload()
    }
  }

  async function openDetail(id: number) {
    mutation.clear()
    try {
      const { data } = await api.get<PurchaseOrder>(`/pedidos-compra/${id}`)
      setDetail(data)
    } catch (error) {
      mutation.run(() => Promise.reject(error))
    }
  }

  async function transition(order: PurchaseOrder, action: 'aprobar' | 'recibir' | 'cancelar') {
    const messages = { aprobar: '¿Aprobar este pedido?', recibir: '¿Confirmar la recepción? Esta acción incrementará el inventario.', cancelar: '¿Cancelar este pedido?' }
    if (!window.confirm(messages[action])) return
    const statusMessages = { aprobar: 'Pedido aprobado.', recibir: 'Pedido recibido; el inventario fue actualizado.', cancelar: 'Pedido cancelado.' }
    const saved = await mutation.run(() => api.patch(`/pedidos-compra/${order.id}/${action}`), statusMessages[action])
    if (saved) {
      list.reload()
      if (detail?.id === order.id) void openDetail(order.id)
    }
  }

  const columns: TableColumn<PurchaseOrder>[] = [
    { title: 'Pedido', render: (item) => `#${item.id}` },
    { title: 'Proveedor', render: (item) => item.supplierName },
    { title: 'Sucursal', render: (item) => item.branchName },
    { title: 'Estado', render: (item) => <span className={`status-pill status-${item.status.toLowerCase()}`}>{item.status}</span> },
    { title: 'Prometida', render: (item) => formatDate(item.promisedDate) },
    { title: 'Ítems', render: (item) => item.items.length },
    { title: 'Acciones', render: (item) => <div className="module-actions">
      <button className="module-button module-button-quiet" type="button" onClick={() => void openDetail(item.id)}>Detalle</button>
      {canManage && item.status === 'PENDIENTE' && <button className="module-button module-button-primary" type="button" onClick={() => void transition(item, 'aprobar')}>Aprobar</button>}
      {canManage && item.status === 'APROBADO' && <button className="module-button module-button-primary" type="button" onClick={() => void transition(item, 'recibir')}>Recibir</button>}
      {canManage && (item.status === 'PENDIENTE' || item.status === 'APROBADO') && <button className="module-button module-button-danger" type="button" onClick={() => void transition(item, 'cancelar')}>Cancelar</button>}
    </div> },
  ]

  return (
    <ModuleFrame title="Pedidos de compra" description="Crea pedidos y gestiona su ciclo: pendiente, aprobado, recibido o cancelado.">
      {canManage && <section className="module-card">
        <h2>Crear pedido</h2>
        <form className="module-form module-form-grid" onSubmit={(event) => void createOrder(event)}>
          <label className="module-field">Proveedor<select value={form.supplierId} onChange={(event) => setForm((current) => ({ ...current, supplierId: event.target.value }))} required><option value="">Selecciona un proveedor</option>{suppliers.items.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
          <label className="module-field">Sucursal<select value={form.branchId} onChange={(event) => setForm((current) => ({ ...current, branchId: event.target.value }))} required><option value="">Selecciona una sucursal</option>{branches.items.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
          <label className="module-field">Fecha prometida<input type="date" min={todayPlusDays(0)} value={form.promisedDate} onChange={(event) => setForm((current) => ({ ...current, promisedDate: event.target.value }))} required /></label>
          <div className="order-items">
            <div className="module-card-heading"><h3>Productos</h3><button className="module-button module-button-quiet" type="button" onClick={() => setItems((current) => [...current, { productId: '', quantity: '1' }])}>Añadir línea</button></div>
            {items.map((item, index) => <div className="order-item-row" key={index}>
              <label className="module-field">Producto<select value={item.productId} onChange={(event) => updateItem(index, 'productId', event.target.value)} required><option value="">Selecciona un producto</option>{products.items.map((product) => <option key={product.id} value={product.id}>{product.name}</option>)}</select></label>
              <label className="module-field">Cantidad<input type="number" min="1" step="1" value={item.quantity} onChange={(event) => updateItem(index, 'quantity', event.target.value)} required /></label>
              {items.length > 1 && <button className="module-button module-button-danger" type="button" onClick={() => setItems((current) => current.filter((_, currentIndex) => currentIndex !== index))}>Quitar</button>}
            </div>)}
          </div>
          <div className="module-actions form-actions"><button className="module-button module-button-primary" type="submit">Crear pedido</button></div>
        </form>
        <MutationFeedback {...mutation} />
      </section>}
      {detail && <section className="module-card detail-card">
        <div className="module-card-heading"><h2>Pedido #{detail.id}</h2><button className="module-button module-button-quiet" type="button" onClick={() => setDetail(null)}>Cerrar</button></div>
        <p>{detail.supplierName} · {detail.branchName} · <strong>{detail.status}</strong></p>
        <p>Creado: {formatDate(detail.createdAt)} · Entrega prometida: {formatDate(detail.promisedDate)} · Recibido: {formatDate(detail.deliveredDate)}</p>
        <ul className="detail-list">{detail.items.map((item: PurchaseOrderItem) => <li key={item.id}>{item.productName} · {item.quantity} unidades</li>)}</ul>
      </section>}
      <section className="module-card">
        <div className="module-card-heading"><h2>Pedidos</h2><div className="module-filters">
          <label className="module-field compact-field">Estado<select value={status} onChange={(event) => setStatus(event.target.value)}><option value="">Todos</option><option>PENDIENTE</option><option>APROBADO</option><option>RECIBIDO</option><option>CANCELADO</option></select></label>
          <label className="module-field compact-field">Sucursal<select value={branchId} onChange={(event) => setBranchId(event.target.value)}><option value="">Todas</option>{branches.items.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
          <label className="module-field compact-field">Proveedor<select value={supplierId} onChange={(event) => setSupplierId(event.target.value)}><option value="">Todos</option>{suppliers.items.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
        </div></div>
        <MutationFeedback {...mutation} />
        <DataTable columns={columns} rows={list.items} rowKey={(item) => item.id} loading={list.loading} error={list.error} onRetry={list.reload} emptyText="No hay pedidos para esos filtros." />
      </section>
    </ModuleFrame>
  )
}

function ReportsPage() {
  const branches = useApiList<{ id: number; name: string }>('/sucursales')
  const mutation = useMutation()
  const [filters, setFilters] = useState({ desde: '', hasta: '', sucursalId: '' })

  async function download(path: string, filename: string, includeDates: boolean) {
    const params = {
      ...(includeDates && filters.desde ? { desde: filters.desde } : {}),
      ...(includeDates && filters.hasta ? { hasta: filters.hasta } : {}),
      ...(filters.sucursalId ? { sucursalId: Number(filters.sucursalId) } : {}),
    }
    await mutation.run(async () => {
      const { data } = await api.get<Blob>(path, { params, responseType: 'blob' })
      const type = data.type || 'text/csv;charset=utf-8'
      downloadCsv(new Blob([data], { type }), filename)
    }, 'Reporte descargado correctamente.')
  }

  return (
    <ModuleFrame title="Reportes" description="Descarga reportes CSV generados por el backend.">
      <section className="module-card">
        <h2>Filtros de exportación</h2>
        <div className="module-form module-form-grid">
          <label className="module-field">Desde<input type="date" value={filters.desde} max={filters.hasta || undefined} onChange={(event) => setFilters((current) => ({ ...current, desde: event.target.value }))} /></label>
          <label className="module-field">Hasta<input type="date" value={filters.hasta} min={filters.desde || undefined} onChange={(event) => setFilters((current) => ({ ...current, hasta: event.target.value }))} /></label>
          <label className="module-field">Sucursal<select value={filters.sucursalId} onChange={(event) => setFilters((current) => ({ ...current, sucursalId: event.target.value }))}><option value="">Todas</option>{branches.items.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
        </div>
        <MutationFeedback {...mutation} />
      </section>
      <section className="module-card report-grid">
        <article className="report-card"><span className="eyebrow">SCM</span><h2>Inventario crítico</h2><p>Productos con stock en cero o por debajo del mínimo.</p><button className="module-button module-button-primary" type="button" onClick={() => void download('/reportes/inventario-critico', 'inventario-critico.csv', false)}>Descargar CSV</button></article>
        <article className="report-card"><span className="eyebrow">POS</span><h2>Ventas por sucursal</h2><p>Consolidado de ventas dentro del periodo seleccionado.</p><button className="module-button module-button-primary" type="button" onClick={() => void download('/reportes/ventas-sucursal', 'ventas-sucursal.csv', true)}>Descargar CSV</button></article>
      </section>
      {branches.error && <p className="module-error" role="alert">{branches.error}</p>}
    </ModuleFrame>
  )
}

export default function ScmOperations({ page, roles }: { page: 'products' | 'suppliers' | 'inventory' | 'orders' | 'reports'; roles: string[] }) {
  const canAdmin = roles.includes('ADMIN')
  const canManage = canAdmin || roles.includes('GERENTE')
  if (page === 'products') return <ProductsPage canAdmin={canAdmin} />
  if (page === 'suppliers') return <SuppliersPage canAdmin={canAdmin} />
  if (page === 'inventory') return <InventoryPage canManage={canManage} />
  if (page === 'orders') return <PurchaseOrdersPage canManage={canManage} />
  return <ReportsPage />
}
