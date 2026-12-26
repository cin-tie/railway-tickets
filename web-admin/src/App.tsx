import { Link, NavLink, Outlet, Route, Routes } from 'react-router-dom'
import { logout, username } from './auth'
import ThemeToggle from './ThemeToggle'
import AccountPage from './pages/AccountPage'
import DashboardPage from './pages/DashboardPage'
import OrderDetailPage from './pages/OrderDetailPage'
import OrderWizardPage from './pages/OrderWizardPage'
import OrdersPage from './pages/OrdersPage'
import PassengersPage from './pages/PassengersPage'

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
          <NavLink to="/passengers">Пассажиры</NavLink>
          <span className="soon">Рейсы · скоро</span>
          <span className="soon">Справочники · скоро</span>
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
        <Route path="passengers" element={<PassengersPage />} />
        <Route path="passengers/:id" element={<AccountPage />} />
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  )
}
