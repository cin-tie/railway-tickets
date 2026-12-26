import { NavLink, Outlet, Route, Routes } from 'react-router-dom'
import { logout, username } from './auth'
import DashboardPage from './pages/DashboardPage'
import OrderDetailPage from './pages/OrderDetailPage'
import OrdersPage from './pages/OrdersPage'

function Layout() {
  return (
    <div className="shell">
      <aside className="sidebar">
        <div className="brand">🚆 Railway Admin</div>
        <nav>
          <NavLink to="/" end>
            Дашборд
          </NavLink>
          <NavLink to="/orders">Заказы</NavLink>
          <span className="soon">Рейсы · скоро</span>
          <span className="soon">Справочники · скоро</span>
          <span className="soon">Пассажиры · скоро</span>
        </nav>
        <div className="user">
          <div className="muted">Вы вошли как</div>
          <strong>{username()}</strong>
          <button className="btn small" onClick={() => void logout()}>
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
        <Route path="orders/:id" element={<OrderDetailPage />} />
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  )
}
