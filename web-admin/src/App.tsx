import { Link, NavLink, Navigate, Outlet, Route, Routes } from 'react-router-dom'
import { logout, username } from './auth'
import ThemeToggle from './ThemeToggle'
import AccountPage from './pages/AccountPage'
import DashboardPage from './pages/DashboardPage'
import OrderDetailPage from './pages/OrderDetailPage'
import OrderWizardPage from './pages/OrderWizardPage'
import OrdersPage from './pages/OrdersPage'
import PassengersPage from './pages/PassengersPage'
import TripDetailPage from './pages/TripDetailPage'
import TripsPage from './pages/TripsPage'
import CarriageTypesTab from './pages/reference/CarriageTypesTab'
import CategoriesTab from './pages/reference/CategoriesTab'
import FaresTab from './pages/reference/FaresTab'
import ReferenceLayout from './pages/reference/ReferenceLayout'
import RoutesTab from './pages/reference/RoutesTab'
import StationsTab from './pages/reference/StationsTab'
import TrainsTab from './pages/reference/TrainsTab'

function Layout() {
  return (
    <div className="shell">
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark" aria-hidden="true" />
          <div>
            <div className="brand-name">Railway</div>
            <div className="brand-sub">администрирование</div>
          </div>
        </div>
        <nav>
          <Link to="/orders/new" className="btn side-cta">
            Оформить заказ
          </Link>
          <NavLink to="/" end>
            Дашборд
          </NavLink>
          <NavLink to="/orders" end>
            Заказы
          </NavLink>
          <NavLink to="/trips">Рейсы</NavLink>
          <NavLink to="/passengers">Пассажиры</NavLink>
          <NavLink to="/reference">Справочники</NavLink>
        </nav>
        <div className="user">
          <ThemeToggle />
          <div className="muted">Вы вошли как</div>
          <strong>{username()}</strong>
          <button className="btn ghost small" onClick={() => void logout()}>
            Выйти
          </button>
        </div>
      </aside>
      <main className="content">
        <Outlet />
      </main>
    </div>
  )
}

function NotFound() {
  return <h2>Страница не найдена</h2>
}

export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<DashboardPage />} />
        <Route path="orders" element={<OrdersPage />} />
        <Route path="orders/new" element={<OrderWizardPage />} />
        <Route path="orders/:id" element={<OrderDetailPage />} />
        <Route path="trips" element={<TripsPage />} />
        <Route path="trips/:id" element={<TripDetailPage />} />
        <Route path="passengers" element={<PassengersPage />} />
        <Route path="passengers/:id" element={<AccountPage />} />
        <Route path="reference" element={<ReferenceLayout />}>
          <Route index element={<Navigate to="stations" replace />} />
          <Route path="stations" element={<StationsTab />} />
          <Route path="carriage-types" element={<CarriageTypesTab />} />
          <Route path="categories" element={<CategoriesTab />} />
          <Route path="trains" element={<TrainsTab />} />
          <Route path="routes" element={<RoutesTab />} />
          <Route path="fares" element={<FaresTab />} />
        </Route>
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  )
}
