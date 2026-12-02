import { useCallback, useEffect, useState } from 'react'
import axios from 'axios'
import { api } from './api'

export type OperationsPage =
  | 'products'
  | 'suppliers'
  | 'inventory'
  | 'orders'
  | 'sales'
  | 'customers'
  | 'agents'
  | 'reports'

export interface Branch {
  id: number
  name: string
  city: string
}

export interface Supplier {
  id: number
  name: string
  contact: string
  active: boolean
}

export interface Product {
  id: number
  name: string
  category: string
  cost: number
  price: number
  minStock: number
  supplierId: number
  supplierName: string
  active: boolean
}

export interface InventoryItem {
  id: number
  productId: number
  productName: string
  category: string
  branchId: number
  branchName: string
  quantity: number
  minStock: number
  belowMinimum: boolean
}

export interface InventoryAdjustment {
  id: number
  productId: number
  productName: string
  branchId: number
  branchName: string
  delta: number
  reason: string
  userId: number
  date: string
}

export interface PurchaseOrderItem {
  id: number
  productId: number
  productName: string
  quantity: number
}

export interface PurchaseOrder {
  id: number
  supplierId: number
  supplierName: string
  branchId: number
  branchName: string
  userId: number
  status: 'PENDIENTE' | 'APROBADO' | 'RECIBIDO' | 'CANCELADO'
  createdAt: string
  promisedDate: string
  deliveredDate: string | null
  items: PurchaseOrderItem[]
}

export interface Customer {
  id: number
  name: string
  document: string
  email: string
  registeredAt: string
}

export interface SaleSummary {
  id: number
  branchId: number
  branchName: string
  customerId: number | null
  customerName: string | null
  userId: number
  date: string
  total: number
}

export interface SaleItem {
  id: number
  productId: number
  productName: string
  quantity: number
  unitPrice: number
  subtotal: number
}

export interface SaleDetail extends SaleSummary {
  items: SaleItem[]
}

export interface ChatAnswer {
  aiGenerated: boolean
  disclaimer: string
  usedLlm: boolean
  hasEnoughInformation: boolean
  toolsUsed: string[]
  answer: string
  dataSnapshot: Record<string, unknown>
}

export interface ChatHistory {
  id: number
  userId: number
  question: string
  answer: string
  toolsUsed: string
  date: string
}

export interface AgentLog {
  id: number
  agent: string
  action: string
  input: string
  output: string
  date: string
}

export interface InventoryRecommendation {
  productId: number
  productName: string
  category: string
  branchId: number
  branchName: string
  supplierId: number
  supplierName: string
  supplierContact: string
  supplierActive: boolean
  currentStock: number
  minStock: number
  avgDailySales: number
  coverageDays: number
  priority: string
  commercialTrend: string
  trendChangePct: number
  baseSuggestedQuantity: number
  suggestedQuantity: number
  justification: string
}

export interface InventoryAnalysis {
  aiGenerated: boolean
  disclaimer: string
  usedLlm: boolean
  branchId: number | null
  targetCoverageDays: number
  totalCriticalItems: number
  commercialAgentConsulted: boolean
  recommendations: InventoryRecommendation[]
  executiveSummary: string
}

export interface CommercialRecommendation {
  productId: number
  productName: string
  category: string
  recentUnits: number
  previousUnits: number
  changePct: number
  trend: string
  avgDailyUnits: number
  suggestedAction: string
}

export interface CommercialAnalysis {
  aiGenerated: boolean
  disclaimer: string
  usedLlm: boolean
  from: string
  to: string
  branchId: number | null
  category: string | null
  salesByBranch: { branchId: number; branchName: string; totalSales: number; salesCount: number }[]
  topProducts: { productId: number; productName: string; category: string; unitsSold: number; totalRevenue: number }[]
  growingProducts: CommercialRecommendation[]
  decliningProducts: CommercialRecommendation[]
  lowTurnoverProducts: { productId: number; productName: string; category: string; unitsSold: number; totalStock: number }[]
  suggestedActions: string[]
  executiveSummary: string
}

export interface ApiProblem {
  message: string
  fieldErrors: Record<string, string>
}

export function getApiProblem(error: unknown): ApiProblem {
  if (axios.isAxiosError(error)) {
    const data: unknown = error.response?.data
    if (typeof data === 'object' && data !== null) {
      const payload = data as { message?: unknown; fieldErrors?: unknown }
      const fieldErrors =
        typeof payload.fieldErrors === 'object' && payload.fieldErrors !== null
          ? Object.fromEntries(
              Object.entries(payload.fieldErrors).filter((entry): entry is [string, string] => typeof entry[1] === 'string'),
            )
          : {}
      if (typeof payload.message === 'string' && payload.message.trim()) {
        return { message: payload.message, fieldErrors }
      }
    }

    if (error.response?.status === 401) {
      return { message: 'Tu sesión expiró. Inicia sesión de nuevo.', fieldErrors: {} }
    }
    if (error.response?.status === 403) {
      return { message: 'Tu rol no tiene permiso para realizar esta acción.', fieldErrors: {} }
    }
    if (!error.response) {
      return { message: 'No se pudo conectar con el servidor. Verifica que el backend esté disponible.', fieldErrors: {} }
    }
  }

  return { message: 'Ocurrió un error inesperado al comunicarse con el servidor.', fieldErrors: {} }
}

export function useApiList<T>(path: string, params: Record<string, string | number | boolean> = {}) {
  const [items, setItems] = useState<T[]>([])
  const [request, setRequest] = useState({ key: '', loading: true, error: '' })
  const [revision, setRevision] = useState(0)
  const paramsKey = JSON.stringify(params)

  const reload = useCallback(() => {
    setRequest({ key: paramsKey, loading: true, error: '' })
    setRevision((value) => value + 1)
  }, [paramsKey])
  const loading = request.key !== paramsKey || request.loading
  const error = request.key === paramsKey ? request.error : ''

  useEffect(() => {
    let active = true
    const query = JSON.parse(paramsKey) as Record<string, string | number | boolean>

    api.get<T[]>(path, { params: query })
      .then(({ data }) => {
        if (active) {
          setItems(data)
          setRequest({ key: paramsKey, loading: false, error: '' })
        }
      })
      .catch((requestError: unknown) => {
        if (active) setRequest({ key: paramsKey, loading: false, error: getApiProblem(requestError).message })
      })

    return () => { active = false }
  }, [path, paramsKey, revision])

  return { items, setItems, loading, error, reload }
}

export function useMutation() {
  const [error, setError] = useState('')
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [success, setSuccess] = useState('')

  const run = useCallback(async (action: () => Promise<unknown>, successMessage = 'Cambios guardados correctamente.') => {
    setError('')
    setFieldErrors({})
    setSuccess('')
    try {
      await action()
      setSuccess(successMessage)
      return true
    } catch (requestError) {
      const problem = getApiProblem(requestError)
      setError(problem.message)
      setFieldErrors(problem.fieldErrors)
      return false
    }
  }, [])

  return { error, fieldErrors, success, run, clear: () => { setError(''); setFieldErrors({}); setSuccess('') } }
}

export function formatMoney(value: number) {
  return new Intl.NumberFormat('es-CO', { style: 'currency', currency: 'COP', maximumFractionDigits: 0 }).format(value)
}

export function formatDate(value: string | null | undefined) {
  if (!value) return '—'
  const date = new Date(value.includes('T') ? value : `${value}T12:00:00`)
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat('es-CO', { dateStyle: 'medium', timeStyle: value.includes('T') ? 'short' : undefined }).format(date)
}

export function localDateString(date: Date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

export function todayPlusDays(days: number) {
  const date = new Date()
  date.setDate(date.getDate() + days)
  return localDateString(date)
}

export function downloadCsv(data: Blob, filename: string) {
  const url = URL.createObjectURL(data)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  window.setTimeout(() => URL.revokeObjectURL(url), 0)
}
