export interface Branch {
  id: number
  name: string
  city: string
}

export interface Product {
  id: number
  name: string
  category: string
  active: boolean
}

export interface KpiMetric {
  key: string
  name: string
  value: number
  unit: string
  definition: string
  formula: string
  period: string
  source: string
  interpretation: string
}

export interface DashboardKpisResponse {
  from: string
  to: string
  branchId: number | null
  category: string | null
  kpis: KpiMetric[]
}

export interface BranchSalesPoint {
  branchId: number
  branchName: string
  totalSales: number
  salesCount: number
}

export interface DailySalesPoint {
  date: string
  totalSales: number
  salesCount: number
}

export interface TopProductPoint {
  productId: number
  productName: string
  category: string
  unitsSold: number
  totalRevenue: number
}

export interface DashboardFilters {
  desde: string
  hasta: string
  sucursalId: string
  categoria: string
}

export interface DashboardData {
  kpis: DashboardKpisResponse
  branchSales: BranchSalesPoint[]
  dailySales: DailySalesPoint[]
  topProducts: TopProductPoint[]
}
