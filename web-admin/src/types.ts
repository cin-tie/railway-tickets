export interface Page<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface Station {
  code: string
  name: string
}

export interface Ticket {
  id: string
  ticketNumber: string | null
  carriageNumber: number
  seatNumber: number
  carriageType: string
  category: string
  price: number
  status: string
  issuedAt: string | null
  travelerId: string
  passenger: string
  birthDate: string
  phone: string
  documentType: string
  documentNumber: string
}

export interface HistoryItem {
  from: string | null
  to: string
  reason: string | null
  actor: string
  at: string
}

export interface Order {
  id: string
  accountId: string
  status: string
  cancelReason: string | null
  createdBy: string
  tripId: number
  trainNumber: string
  from: Station
  to: Station
  departureAt: string
  arrivalAt: string
  contactEmail: string
  totalAmount: number
  refundAmount: number | null
  currency: string
  expiresAt: string | null
  createdAt: string
  tickets: Ticket[]
  history?: HistoryItem[]
}

export interface RefundPreview {
  allowed: boolean
  percent: number
  amount: number
  minutesBeforeDeparture: number
  message: string
}

export interface Stats {
  from: string
  to: string
  ordersTotal: number
  byStatus: Record<string, number>
  revenue: number
  ticketsSold: number
  revenueByDay: { day: string; orders: number; revenue: number }[]
  topRoutes: { from: string; to: string; orders: number; revenue: number }[]
}

export interface Payment {
  id: string
  orderId: string
  amount: number
  currency: string
  status: string
  failureReason: string | null
  refundedAmount: number
  processedBy: string | null
  createdAt: string
}

export interface Notification {
  id: string
  kind: string
  recipient: string
  subject: string
  status: string
  attempts: number
  error: string | null
  sentAt: string | null
  createdAt: string
}
