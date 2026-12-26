import { useEffect, useMemo, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { api, qs } from '../api'
import { CARRIAGE_LABELS, CATEGORY_LABELS, dateTime, DOCUMENT_LABELS, isoDay, money } from '../format'
import TravelerForm from '../TravelerForm'
import type {
  Account,
  Availability,
  CarriageSeats,
  Order,
  Page,
  Quote,
  SeatMap,
  StationFull,
  Traveler,
  TravelerInput,
  TripSearchResult,
} from '../types'
import { Badge, Card, ErrorBox, Loading, Modal } from '../ui'

/** Не больше четырёх билетов в заказе: то же ограничение действует на сервере. */
const MAX_TICKETS = 4
const STEPS = ['Учётная запись', 'Пассажиры', 'Рейс', 'Места', 'Подтверждение']

interface Seat {
  carriage: number
  seat: number
}

function AccountPicker({ onPick }: { onPick: (id: string) => void }) {
  const [text, setText] = useState('')
  const [query, setQuery] = useState('')
  useEffect(() => {
    const t = setTimeout(() => setQuery(text.trim()), 350)
    return () => clearTimeout(t)
  }, [text])

  const { data, error, isFetching } = useQuery({
    queryKey: ['accounts', query, 0, 'picker'],
    queryFn: () => api<Page<Account>>('GET', `/api/passenger/accounts${qs({ query, size: 8 })}`),
  })

  return (
    <>
      <input
        style={{ width: '100%' }}
        autoFocus
        placeholder="Email, фамилия, телефон или номер документа"
        value={text}
        onChange={(e) => setText(e.target.value)}
      />
      <ErrorBox error={error} />
      <div className="pick-list">
        {data?.content.map((a) => (
          <button type="button" className="pick" key={a.id} onClick={() => onPick(a.id)}>
            <span>
              <strong>{a.email}</strong> {!a.active && <Badge tone="bad">заблокирована</Badge>}
            </span>
            <span className="muted small-text">
              {a.travelers.length ? a.travelers.map((t) => `${t.lastName} ${t.firstName}`).join(', ') : 'пассажиры не добавлены'}
            </span>
          </button>
        ))}
        {data && data.content.length === 0 && <div className="pick-row muted">Ничего не найдено</div>}
        {!data && isFetching && <div className="pick-row muted">Поиск…</div>}
      </div>
    </>
  )
}

function seatRows(count: number): number[][] {
  const seats = Array.from({ length: count }, (_, i) => i + 1)
  const rows: number[][] = []
  for (let i = 0; i < seats.length; i += 4) rows.push(seats.slice(i, i + 4))
  return rows
}

export default function OrderWizardPage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [params] = useSearchParams()

  const [accountId, setAccountId] = useState(params.get('account') ?? '')
  const [selected, setSelected] = useState<string[]>([])
  const [from, setFrom] = useState('MIN')
  const [to, setTo] = useState('BRS')
  const [date, setDate] = useState(isoDay(1))
  const [searched, setSearched] = useState<{ from: string; to: string; date: string } | null>(null)
  const [trip, setTrip] = useState<TripSearchResult | null>(null)
  const [seats, setSeats] = useState<Record<string, Seat>>({})
  const [active, setActive] = useState<string | null>(null)
  const [carriage, setCarriage] = useState<number | null>(null)
  const [adding, setAdding] = useState(false)

  // ---------- данные ----------
  const account = useQuery({
    queryKey: ['account', accountId],
    enabled: !!accountId,
    queryFn: () => api<Account>('GET', `/api/passenger/accounts/${accountId}`),
  })
  const travelers = useMemo(() => account.data?.travelers ?? [], [account.data])
  const byId = useMemo(() => new Map(travelers.map((t) => [t.id, t] as const)), [travelers])
  const chosen = selected.filter((id) => byId.has(id))
  const usable = !!account.data?.active

  const stations = useQuery({
    queryKey: ['stations'],
    queryFn: () => api<StationFull[]>('GET', '/api/catalog/stations'),
    staleTime: 60_000,
  })

  const found = useQuery({
    queryKey: ['trip-search', searched],
    enabled: !!searched,
    queryFn: () => {
      const s = searched!
      return api<TripSearchResult[]>('GET', `/api/catalog/trips/search${qs({ from: s.from, to: s.to, date: s.date })}`)
    },
  })

  const avail = useQuery({
    queryKey: ['availability', found.data?.map((r) => r.tripId)],
    enabled: !!found.data && found.data.length > 0,
    queryFn: () =>
      api<Availability[]>('POST', '/api/inventory/availability/batch', {
        items: found.data!.map((r) => ({ tripId: r.tripId, from: r.fromOrder, to: r.toOrder })),
      }),
  })
  const availById = Object.fromEntries((avail.data ?? []).map((a) => [a.tripId, a]))

  const seatMap = useQuery({
    queryKey: ['seatmap', trip?.tripId, trip?.fromOrder, trip?.toOrder],
    enabled: !!trip,
    refetchInterval: 15_000,
    queryFn: () =>
      api<SeatMap>('GET', `/api/inventory/trips/${trip!.tripId}/seats${qs({ from: trip!.fromOrder, to: trip!.toOrder })}`),
  })

  // ---------- производные значения ----------
  const activeId = active && chosen.includes(active) ? active : (chosen.find((id) => !seats[id]) ?? null)
  const complete = chosen.length > 0 && chosen.every((id) => seats[id])
  const currentCarriage: CarriageSeats | undefined =
    seatMap.data?.carriages.find((c) => c.carriageNumber === carriage) ?? seatMap.data?.carriages[0]

  const owner = new Map<string, string>() // "вагон/место" -> пассажир
  for (const [travelerId, s] of Object.entries(seats)) owner.set(`${s.carriage}/${s.seat}`, travelerId)

  const quoteKey = chosen.map((id) => `${id}:${seats[id]?.carriage}/${seats[id]?.seat}`).join('|')
  const quote = useQuery({
    queryKey: ['quote', trip?.tripId, quoteKey],
    enabled: !!trip && complete,
    retry: false,
    queryFn: () =>
      api<Quote>('POST', `/api/catalog/trips/${trip!.tripId}/quote`, {
        fromStation: trip!.from.code,
        toStation: trip!.to.code,
        tickets: chosen.map((id) => ({
          carriageNumber: seats[id].carriage,
          seatNumber: seats[id].seat,
          birthDate: byId.get(id)!.birthDate,
        })),
      }),
  })

  const create = useMutation({
    mutationFn: () =>
      api<Order>('POST', '/api/order/orders', {
        accountId,
        tripId: trip!.tripId,
        fromStation: trip!.from.code,
        toStation: trip!.to.code,
        tickets: chosen.map((id) => ({
          carriageNumber: seats[id].carriage,
          seatNumber: seats[id].seat,
          travelerId: id,
        })),
      }),
    onSuccess: (order) => {
      void queryClient.invalidateQueries({ queryKey: ['orders'] })
      navigate(`/orders/${order.id}`)
    },
  })

  // ---------- действия ----------
  const pickAccount = (id: string) => {
    setAccountId(id)
    setSelected([])
    setSeats({})
    setTrip(null)
    setSearched(null)
    setActive(null)
    setCarriage(null)
  }

  const toggleTraveler = (id: string) => {
    if (selected.includes(id)) {
      setSelected(selected.filter((x) => x !== id))
      const rest = { ...seats }
      delete rest[id]
      setSeats(rest)
    } else if (selected.length < MAX_TICKETS) {
      setSelected([...selected, id])
    }
  }

  const addTraveler = async (values: TravelerInput) => {
    const created = await api<Traveler>('POST', `/api/passenger/accounts/${accountId}/travelers`, values)
    await queryClient.invalidateQueries({ queryKey: ['account', accountId] })
    setAdding(false)
    if (selected.length < MAX_TICKETS) setSelected([...selected, created.id])
  }

  const search = () => {
    setSearched({ from, to, date })
    setTrip(null)
    setSeats({})
    setActive(null)
    setCarriage(null)
  }

  const chooseTrip = (r: TripSearchResult) => {
    setTrip(r)
    setSeats({})
    setActive(null)
    setCarriage(null)
  }

  /** Клик по занятому мной месту снимает его. Клик по свободному ставит активного пассажира на это место. */
  const clickSeat = (carriageNumber: number, seatNumber: number) => {
    const holder = owner.get(`${carriageNumber}/${seatNumber}`)
    if (holder) {
      const rest = { ...seats }
      delete rest[holder]
      setSeats(rest)
      setActive(holder)
      return
    }
    if (!activeId) return
    const next = { ...seats, [activeId]: { carriage: carriageNumber, seat: seatNumber } }
    setSeats(next)
    setActive(chosen.find((id) => !next[id]) ?? activeId)
  }

  const renderSeat = (c: CarriageSeats, n: number) => {
    const holder = owner.get(`${c.carriageNumber}/${n}`)
    const busy = c.occupied.includes(n)
    const cls = holder ? (holder === activeId ? 'seat active' : 'seat mine') : busy ? 'seat busy' : 'seat'
    const title = holder ? byId.get(holder)?.fullName : busy ? 'занято' : 'свободно'
    return (
      <button key={n} type="button" className={cls} title={title} disabled={busy && !holder} onClick={() => clickSeat(c.carriageNumber, n)}>
        {n}
      </button>
    )
  }

  // ---------- шаги ----------
  const done = [!!account.data, chosen.length > 0, !!trip, complete, false]
  const current = done.findIndex((d) => !d)

  return (
    <>
      <div className="page-head">
        <h2>Оформление заказа</h2>
      </div>

      <ol className="steps">
        {STEPS.map((label, i) => (
          <li key={label} className={`step${done[i] ? ' done' : i === current ? ' current' : ''}`}>
            <span className="n">{i + 1}</span>
            {label}
          </li>
        ))}
      </ol>

      <Card
        title="1. Учётная запись"
        right={
          account.data && (
            <button className="btn ghost small" onClick={() => pickAccount('')}>
              Сменить
            </button>
          )
        }
      >
        {!accountId && <AccountPicker onPick={pickAccount} />}
        {accountId && account.isLoading && <Loading />}
        <ErrorBox error={account.error} />
        {account.data && (
          <div className="row">
            <strong>{account.data.email}</strong>
            {account.data.hasLogin ? <Badge tone="ok">есть вход</Badge> : <Badge tone="warn">без входа</Badge>}
            {!account.data.active && <Badge tone="bad">заблокирована</Badge>}
          </div>
        )}
        {account.data && !account.data.active && (
          <div className="alert" style={{ marginTop: 12 }}>
            Учётная запись заблокирована, оформить заказ нельзя. Разблокировать её можно в разделе «Пассажиры».
          </div>
        )}
      </Card>

      {usable && (
        <Card
          title={`2. Кто едет (выбрано ${chosen.length} из ${MAX_TICKETS})`}
          right={
            <button className="btn ghost small" onClick={() => setAdding(true)}>
              Добавить пассажира
            </button>
          }
        >
          {travelers.length === 0 ? (
            <div className="muted">На учётной записи нет пассажиров. Добавьте первого.</div>
          ) : (
            <div className="pick-list">
              {travelers.map((t) => {
                const on = selected.includes(t.id)
                return (
                  <label key={t.id} className="pick-row">
                    <input type="checkbox" checked={on} disabled={!on && selected.length >= MAX_TICKETS} onChange={() => toggleTraveler(t.id)} />
                    <span>
                      <strong>{t.fullName}</strong> {t.self && <Badge tone="info">владелец</Badge>}
                      <span className="muted small-text block">
                        {t.birthDate} · {DOCUMENT_LABELS[t.documentType] ?? t.documentType} {t.documentNumber}
                      </span>
                    </span>
                  </label>
                )
              })}
            </div>
          )}
        </Card>
      )}

      {usable && chosen.length > 0 && (
        <Card title="3. Рейс">
          <div className="filters">
            <label>
              откуда
              <select value={from} onChange={(e) => setFrom(e.target.value)}>
                {stations.data?.map((s) => (
                  <option key={s.code} value={s.code}>
                    {s.name}
                  </option>
                ))}
              </select>
            </label>
            <label>
              куда
              <select value={to} onChange={(e) => setTo(e.target.value)}>
                {stations.data?.map((s) => (
                  <option key={s.code} value={s.code}>
                    {s.name}
                  </option>
                ))}
              </select>
            </label>
            <label>
              дата
              <input type="date" value={date} onChange={(e) => setDate(e.target.value)} />
            </label>
            <button className="btn" disabled={from === to || !date} onClick={search}>
              Найти рейсы
            </button>
          </div>
          {from === to && <div className="muted small-text">Станции отправления и прибытия должны отличаться</div>}

          <ErrorBox error={found.error} />
          {found.isFetching && <Loading />}
          {found.data && found.data.length === 0 && (
            <div className="muted" style={{ marginTop: 12 }}>
              Рейсов не найдено. Проверьте направление и дату: продажа открыта за 90 дней и закрывается за 10 минут до отправления.
            </div>
          )}
          <div className="trips">
            {found.data?.map((r) => {
              const a = availById[r.tripId]
              const picked = trip?.tripId === r.tripId
              return (
                <div key={r.tripId} className={`trip${picked ? ' on' : ''}`}>
                  <div>
                    <strong>{dateTime(r.departureAt)}</strong> → {dateTime(r.arrivalAt)}{' '}
                    <span className="muted">
                      · поезд {r.trainNumber} · {r.distanceKm} км
                    </span>
                    <div className="chips">
                      {Object.entries(r.prices).map(([type, price]) => (
                        <span className="chip" key={type}>
                          {CARRIAGE_LABELS[type] ?? type} {money(price)}
                          {a ? ` · свободно ${a.byType.find((b) => b.carriageType === type)?.free ?? 0}` : ''}
                        </span>
                      ))}
                    </div>
                  </div>
                  <button className="btn" onClick={() => chooseTrip(r)}>
                    {picked ? 'Выбрано' : 'Выбрать'}
                  </button>
                </div>
              )
            })}
          </div>
          {found.data && found.data.length > 0 && <div className="muted small-text" style={{ marginTop: 8 }}>Цены указаны для взрослого пассажира</div>}
        </Card>
      )}

      {usable && chosen.length > 0 && trip && (
        <Card
          title="4. Места"
          right={
            <span className="muted small-text">
              участок {trip.from.name} → {trip.to.name}
            </span>
          }
        >
          {seatMap.isLoading && <Loading />}
          <ErrorBox error={seatMap.error} />
          {seatMap.data && currentCarriage && (
            <div className="seat-layout">
              <div>
                <div className="tabs">
                  {seatMap.data.carriages.map((c) => (
                    <button
                      key={c.carriageNumber}
                      type="button"
                      className={`tab${c.carriageNumber === currentCarriage.carriageNumber ? ' on' : ''}`}
                      onClick={() => setCarriage(c.carriageNumber)}
                    >
                      №{c.carriageNumber} · {CARRIAGE_LABELS[c.carriageType] ?? c.carriageType} · {c.freeCount}
                    </button>
                  ))}
                </div>
                <div className="seat-wrap">
                  {seatRows(currentCarriage.seatsCount).map((row, i) => (
                    <div className="seat-row" key={i}>
                      <div className="seat-pair">{row.slice(0, 2).map((n) => renderSeat(currentCarriage, n))}</div>
                      <div className="seat-pair">{row.slice(2).map((n) => renderSeat(currentCarriage, n))}</div>
                    </div>
                  ))}
                </div>
                <div className="legend">
                  <span>
                    <i />
                    свободно
                  </span>
                  <span>
                    <i className="busy" />
                    занято
                  </span>
                  <span>
                    <i className="active" />
                    выбранный пассажир
                  </span>
                  <span>
                    <i className="mine" />
                    другие пассажиры заказа
                  </span>
                </div>
              </div>

              <div>
                <div className="muted small-text">Выберите пассажира, затем место на схеме. Клик по своему месту снимает его.</div>
                <ul className="assign">
                  {chosen.map((id) => {
                    const t = byId.get(id)!
                    const s = seats[id]
                    return (
                      <li key={id}>
                        <button type="button" className={id === activeId ? 'on' : ''} onClick={() => setActive(id)}>
                          <span>
                            {t.lastName} {t.firstName}
                          </span>
                          <span className="muted">{s ? `вагон ${s.carriage}, место ${s.seat}` : 'нет места'}</span>
                        </button>
                      </li>
                    )
                  })}
                </ul>
              </div>
            </div>
          )}
        </Card>
      )}

      {usable && trip && complete && (
        <Card title="5. Подтверждение">
          {quote.isLoading && <Loading />}
          <ErrorBox error={quote.error} />
          {quote.data && (
            <>
              <dl>
                <dt>Маршрут</dt>
                <dd>
                  {quote.data.from.name} → {quote.data.to.name}
                </dd>
                <dt>Поезд</dt>
                <dd>
                  {quote.data.trainNumber} · {quote.data.distanceKm} км
                </dd>
                <dt>Отправление</dt>
                <dd>{dateTime(quote.data.departureAt)}</dd>
                <dt>Прибытие</dt>
                <dd>{dateTime(quote.data.arrivalAt)}</dd>
              </dl>
              <table style={{ marginTop: 12 }}>
                <thead>
                  <tr>
                    <th>Пассажир</th>
                    <th>Вагон / место</th>
                    <th>Категория</th>
                    <th className="num">Цена</th>
                  </tr>
                </thead>
                <tbody>
                  {quote.data.tickets.map((l, i) => (
                    <tr key={`${l.carriageNumber}-${l.seatNumber}`}>
                      <td>{byId.get(chosen[i])?.fullName}</td>
                      <td>
                        {l.carriageNumber} / {l.seatNumber}{' '}
                        <span className="muted small-text">{CARRIAGE_LABELS[l.carriageType] ?? l.carriageType}</span>
                      </td>
                      <td>{CATEGORY_LABELS[l.category] ?? l.category}</td>
                      <td className="num">{money(l.price, quote.data.currency)}</td>
                    </tr>
                  ))}
                  <tr>
                    <td colSpan={3}>
                      <strong>Итого</strong>
                    </td>
                    <td className="num">
                      <strong>{money(quote.data.total, quote.data.currency)}</strong>
                    </td>
                  </tr>
                </tbody>
              </table>
            </>
          )}
          <div className="actions">
            <button className="btn" disabled={create.isPending || !quote.data} onClick={() => create.mutate()}>
              {create.isPending ? 'Оформляем…' : `Оформить заказ на ${money(quote.data?.total, quote.data?.currency)}`}
            </button>
            <ErrorBox error={create.error} />
            <span className="muted small-text">
              Места удерживаются 10 минут, оплата списывается автоматически (эмулятор платёжного шлюза). Откроется карточка заказа.
            </span>
          </div>
        </Card>
      )}

      {adding && (
        <Modal title="Новый пассажир" onClose={() => setAdding(false)}>
          <TravelerForm submitLabel="Добавить и выбрать" onSubmit={addTraveler} onCancel={() => setAdding(false)} />
        </Modal>
      )}
    </>
  )
}
