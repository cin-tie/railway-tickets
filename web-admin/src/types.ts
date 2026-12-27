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

export interface Traveler {
  id: string
  accountId: string
  self: boolean
  lastName: string
  firstName: string
  middleName: string
  fullName: string
  birthDate: string
  phone: string
  documentType: string
  documentNumber: string
}

export interface TravelerInput {
  lastName: string
  firstName: string
  middleName: string
  birthDate: string
  phone: string
  documentType: string
  documentNumber: string
}

export interface Account {
  id: string
  email: string
  hasLogin: boolean
  active: boolean
  createdAt: string
  travelers: Traveler[]
}

export interface StationFull {
  id: number
  code: string
  name: string
  city: string
  timezone: string
}

export interface TripSearchResult {
  tripId: number
  routeCode: string
  trainNumber: string
  trainName: string | null
  from: Station
  to: Station
  fromOrder: number
  toOrder: number
  departureAt: string
  arrivalAt: string
  distanceKm: number
  prices: Record<string, number>
}

export interface TypeAvailability {
  carriageType: string
  total: number
  free: number
}

export interface Availability {
  tripId: number
  status: string
  totalSeats: number
  freeSeats: number
  byType: TypeAvailability[]
}

export interface CarriageSeats {
  carriageNumber: number
  carriageType: string
  seatsCount: number
  freeCount: number
  occupied: number[]
}

export interface SeatMap {
  tripId: number
  status: string
  fromOrder: number
  toOrder: number
  totalSeats: number
  freeSeats: number
  carriages: CarriageSeats[]
}

export interface QuoteLine {
  carriageNumber: number
  seatNumber: number
  carriageType: string
  category: string
  price: number
}

export interface Quote {
  tripId: number
  trainNumber: string
  from: Station
  to: Station
  departureAt: string
  arrivalAt: string
  distanceKm: number
  currency: string
  tickets: QuoteLine[]
  total: number
}

export interface CarriageType {
  id: number
  code: string
  name: string
  seatsCount: number
}

export interface PassengerCategory {
  code: string
  name: string
  coefficient: number
  maxAge: number | null
}

export interface CarriageView {
  carriageNumber: number
  carriageTypeCode: string
  carriageTypeName: string
  seatsCount: number
}

export interface Train {
  id: number
  number: string
  name: string | null
  kind: string
  active: boolean
  totalSeats: number
  carriages: CarriageView[]
}

export interface StopView {
  stopOrder: number
  stationCode: string
  stationName: string
  arrivalOffsetMin: number | null
  departureOffsetMin: number | null
  distanceKm: number
}

export interface RouteFull {
  id: number
  code: string
  name: string
  trainId: number
  trainNumber: string
  active: boolean
  stops: StopView[]
}

export interface Fare {
  id: number
  routeId: number
  routeCode: string
  carriageTypeCode: string
  pricePerKm: number
  validFrom: string
  validTo: string | null
}

export interface TripSummary {
  id: number
  routeId: number
  routeCode: string
  routeName: string
  trainNumber: string
  status: string
  from: Station
  to: Station
  departureAt: string
  arrivalAt: string
}

export interface TripStop {
  stopOrder: number
  station: Station
  arrivalAt: string | null
  departureAt: string | null
  distanceKm: number
}

export interface TripDetail {
  trip: TripSummary
  stops: TripStop[]
  carriages: CarriageView[]
}

export interface GenerateResult {
  created: number
  skippedExisting: number
  skippedPast: number
}
