-- Запоминаем отменённые заказы: если order.cancelled обогнал order.created, брони уже не создаются
CREATE TABLE cancelled_order (
    order_id     UUID PRIMARY KEY,
    cancelled_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
