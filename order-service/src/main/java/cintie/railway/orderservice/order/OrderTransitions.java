package cintie.railway.orderservice.order;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Автомат состояний заказа. Единственное место, где меняется статус:
 * недопустимый переход невозможен, каждый переход пишется в историю с указанием, кто его сделал.
 */
@Component
@RequiredArgsConstructor
public class OrderTransitions {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            OrderStatus.PENDING, EnumSet.of(OrderStatus.RESERVED, OrderStatus.REJECTED, OrderStatus.CANCELLED),
            OrderStatus.RESERVED, EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED),
            OrderStatus.CONFIRMED, EnumSet.of(OrderStatus.REFUND_PENDING),
            OrderStatus.REFUND_PENDING, EnumSet.of(OrderStatus.REFUNDED));

    private final OrderStatusHistoryRepository history;
    private final TicketRepository tickets;
    private final OrderEvents events;

    public void recordCreated(PurchaseOrder o, String actor) {
        history.save(OrderStatusHistory.of(o.getId(), null, OrderStatus.PENDING.name(), "заказ создан", actor));
    }

    public void move(PurchaseOrder o, OrderStatus to, String reason, String actor) {
        if (!ALLOWED.getOrDefault(o.getStatus(), Set.of()).contains(to)) {
            throw new IllegalStateException("Недопустимый переход заказа " + o.getId()
                    + ": " + o.getStatus() + " -> " + to);
        }
        history.save(OrderStatusHistory.of(o.getId(), o.getStatus().name(), to.name(), reason, actor));
        o.setStatus(to);
    }

    /** Отмена неоплаченного заказа: статус, билеты и событие order.cancelled (по нему inventory освободит места). */
    public void cancel(PurchaseOrder o, String reason, String actor) {
        move(o, OrderStatus.CANCELLED, reason, actor);
        o.setCancelReason(reason);
        o.setExpiresAt(null);
        tickets.updateStatus(o.getId(), TicketStatus.CANCELLED);
        events.cancelled(o);
    }

    /** Возврат оплаченного заказа: статус REFUND_PENDING, сумма фиксируется, платёжному сервису уходит запрос. */
    public void requestRefund(PurchaseOrder o, BigDecimal amount, String reason, String actor) {
        move(o, OrderStatus.REFUND_PENDING, reason, actor);
        o.setCancelReason(reason);
        o.setRefundAmount(amount);
        events.refundRequested(o, amount, reason);
    }

    /** Платёжный сервис вернул деньги: билеты аннулируются, места освободятся по order.refunded, придёт письмо. */
    public void completeRefund(PurchaseOrder o, BigDecimal amount, String actor) {
        move(o, OrderStatus.REFUNDED, "деньги возвращены: " + amount, actor);
        o.setRefundAmount(amount);
        tickets.updateStatus(o.getId(), TicketStatus.REFUNDED);
        events.refunded(o, amount);
    }
}
