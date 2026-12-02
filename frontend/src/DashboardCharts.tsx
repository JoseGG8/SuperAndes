import {
  BarChart3,
  CircleHelp,
  Command,
  PackageCheck,
  Store,
} from 'lucide-react'
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import type { BranchSalesPoint, DashboardData, DailySalesPoint, TopProductPoint } from './types'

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

function formatDateTick(value: string) {
  const date = new Date(`${value}T12:00:00`)
  return new Intl.DateTimeFormat('es-CO', { day: 'numeric', month: 'short' }).format(date)
}

function ChartCard({ title, subtitle, icon, className = '', children }: {
  title: string
  subtitle: string
  icon: React.ReactNode
  className?: string
  children: React.ReactNode
}) {
  return (
    <article className={`chart-card ${className}`}>
      <div className="chart-card-heading">
        <span className="chart-icon">{icon}</span>
        <div><h3>{title}</h3><p>{subtitle}</p></div>
        <button type="button" className="chart-more" aria-label={`Información de ${title}`} title={subtitle}><CircleHelp size={16} /></button>
      </div>
      <div className="chart-area">{children}</div>
    </article>
  )
}

function SalesChart({ data }: { data: DailySalesPoint[] }) {
  return (
    <ResponsiveContainer width="100%" height="100%">
      <AreaChart data={data} margin={{ top: 14, right: 12, left: 0, bottom: 0 }}>
        <defs><linearGradient id="salesFill" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="#2f805c" stopOpacity={0.2} /><stop offset="95%" stopColor="#2f805c" stopOpacity={0.01} /></linearGradient></defs>
        <CartesianGrid stroke="#edf0eb" strokeDasharray="3 5" vertical={false} />
        <XAxis dataKey="date" tickFormatter={formatDateTick} tickLine={false} axisLine={false} tick={{ fill: '#8a958d', fontSize: 11 }} minTickGap={28} />
        <YAxis tickFormatter={(value: number) => `${Math.round(value / 1000)}k`} tickLine={false} axisLine={false} tick={{ fill: '#8a958d', fontSize: 11 }} width={42} />
        <Tooltip formatter={(value) => [formatCurrency(Number(value)), 'Ventas']} labelFormatter={(label) => formatDateTick(String(label))} contentStyle={{ borderRadius: 12, border: '1px solid #e8ece7', boxShadow: '0 8px 24px rgba(32, 54, 41, .09)', fontSize: 12 }} />
        <Area type="monotone" dataKey="totalSales" stroke="#347957" strokeWidth={2.5} fill="url(#salesFill)" activeDot={{ r: 5, strokeWidth: 0, fill: '#e8b842' }} />
      </AreaChart>
    </ResponsiveContainer>
  )
}

function BranchChart({ data }: { data: BranchSalesPoint[] }) {
  return (
    <ResponsiveContainer width="100%" height="100%">
      <BarChart data={data} layout="vertical" margin={{ top: 4, right: 12, left: 4, bottom: 0 }}>
        <CartesianGrid stroke="#edf0eb" strokeDasharray="3 5" horizontal={false} />
        <XAxis type="number" tickFormatter={(value: number) => `${Math.round(value / 1000000)}M`} tickLine={false} axisLine={false} tick={{ fill: '#8a958d', fontSize: 11 }} />
        <YAxis type="category" dataKey="branchName" tickLine={false} axisLine={false} tick={{ fill: '#606d64', fontSize: 11 }} width={94} />
        <Tooltip formatter={(value) => [formatCurrency(Number(value)), 'Ventas']} contentStyle={{ borderRadius: 12, border: '1px solid #e8ece7', boxShadow: '0 8px 24px rgba(32, 54, 41, .09)', fontSize: 12 }} />
        <Bar dataKey="totalSales" fill="#4a936d" radius={[0, 6, 6, 0]} barSize={20} />
      </BarChart>
    </ResponsiveContainer>
  )
}

function ProductsChart({ data }: { data: TopProductPoint[] }) {
  const compactData = data.slice(0, 6).map((product) => ({
    ...product,
    shortName: product.productName.length > 19 ? `${product.productName.slice(0, 17)}…` : product.productName,
  }))

  return (
    <ResponsiveContainer width="100%" height="100%">
      <BarChart data={compactData} layout="vertical" margin={{ top: 4, right: 14, left: 4, bottom: 0 }}>
        <CartesianGrid stroke="#edf0eb" strokeDasharray="3 5" horizontal={false} />
        <XAxis type="number" tickLine={false} axisLine={false} tick={{ fill: '#8a958d', fontSize: 11 }} />
        <YAxis type="category" dataKey="shortName" tickLine={false} axisLine={false} tick={{ fill: '#606d64', fontSize: 10 }} width={112} />
        <Tooltip formatter={(value) => [`${formatNumber(Number(value))} unidades`, 'Vendidas']} contentStyle={{ borderRadius: 12, border: '1px solid #e8ece7', boxShadow: '0 8px 24px rgba(32, 54, 41, .09)', fontSize: 12 }} />
        <Bar dataKey="unitsSold" fill="#e6b849" radius={[0, 6, 6, 0]} barSize={17} />
      </BarChart>
    </ResponsiveContainer>
  )
}

function EmptyChart() {
  return <div className="empty-chart"><Command size={24} /><span>Sin datos para este periodo</span></div>
}

export default function DashboardCharts({ data }: { data: DashboardData }) {
  return (
    <section className="charts-grid">
      <ChartCard title="Ventas por día" subtitle="Ingresos diarios en el periodo" icon={<BarChart3 size={17} />} className="chart-wide">
        {data.dailySales.length ? <SalesChart data={data.dailySales} /> : <EmptyChart />}
      </ChartCard>
      <ChartCard title="Ventas por sucursal" subtitle="Comparativo de ingresos" icon={<Store size={17} />}>
        {data.branchSales.length ? <BranchChart data={data.branchSales} /> : <EmptyChart />}
      </ChartCard>
      <ChartCard title="Productos más vendidos" subtitle="Unidades vendidas en el periodo" icon={<PackageCheck size={17} />}>
        {data.topProducts.length ? <ProductsChart data={data.topProducts} /> : <EmptyChart />}
      </ChartCard>
    </section>
  )
}
