import { NavLink, Outlet } from 'react-router-dom'

const TABS: [string, string][] = [
  ['stations', 'Станции'],
  ['carriage-types', 'Типы вагонов'],
  ['categories', 'Категории пассажиров'],
  ['trains', 'Поезда'],
  ['routes', 'Маршруты'],
  ['fares', 'Тарифы'],
]

export default function ReferenceLayout() {
  return (
    <>
      <div className="page-head">
        <h2>Справочники</h2>
      </div>
      <nav className="subnav">
        {TABS.map(([to, label]) => (
          <NavLink key={to} to={to}>
            {label}
          </NavLink>
        ))}
      </nav>
      <Outlet />
    </>
  )
}
