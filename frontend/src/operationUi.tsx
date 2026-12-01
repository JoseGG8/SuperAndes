import type { ReactNode } from 'react'

export function ModuleFrame({ title, description, children }: { title: string; description: string; children: ReactNode }) {
  return (
    <div className="module-page">
      <header className="module-heading">
        <span className="eyebrow">GESTIÓN SUPERANDES</span>
        <h1>{title}</h1>
        <p>{description}</p>
      </header>
      {children}
    </div>
  )
}

export interface TableColumn<T> {
  title: string
  render: (item: T) => ReactNode
}

export function DataTable<T>({
  columns,
  rows,
  rowKey,
  loading,
  error,
  onRetry,
  emptyText = 'No hay registros para mostrar.',
}: {
  columns: TableColumn<T>[]
  rows: T[]
  rowKey: (item: T) => string | number
  loading: boolean
  error: string
  onRetry: () => void
  emptyText?: string
}) {
  return (
    <div className="module-table-wrap">
      {error && <div className="module-error" role="alert">{error}<button type="button" className="module-button module-button-quiet" onClick={onRetry}>Reintentar</button></div>}
      {loading ? <p className="module-state">Cargando información…</p> : rows.length === 0 ? <p className="module-state">{emptyText}</p> : (
        <table className="module-table">
          <thead><tr>{columns.map((column) => <th key={column.title}>{column.title}</th>)}</tr></thead>
          <tbody>{rows.map((row) => <tr key={rowKey(row)}>{columns.map((column) => <td key={column.title}>{column.render(row)}</td>)}</tr>)}</tbody>
        </table>
      )}
    </div>
  )
}

export function MutationFeedback({ error, success, fieldErrors }: { error: string; success: string; fieldErrors: Record<string, string> }) {
  return (
    <>
      {error && <div className="module-error" role="alert">{error}</div>}
      {Object.keys(fieldErrors).length > 0 && (
        <ul className="field-errors" role="alert">
          {Object.entries(fieldErrors).map(([field, message]) => <li key={field}><strong>{field}:</strong> {message}</li>)}
        </ul>
      )}
      {success && <p className="module-success" role="status">{success}</p>}
    </>
  )
}
