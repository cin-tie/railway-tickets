package cintie.railway.notificationservice.notification;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;

import cintie.railway.notificationservice.events.NotificationMessages;

/** Тексты писем. Время показывается по Минску, суммы с двумя знаками. */
final class EmailTexts {

    record Mail(String subject, String body) {}

    private static final ZoneId ZONE = ZoneId.of("Europe/Minsk");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private static final Map<String, String> CARRIAGE = Map.of(
            "SEAT", "сидячий", "PLATZKART", "плацкарт", "COUPE", "купе", "LUX", "СВ");

    private static final Map<String, String> REASONS = Map.of(
            "PAYMENT_FAILED", "платёж не прошёл",
            "EXPIRED", "истекло время на оплату",
            "TIMEOUT", "заказ не удалось обработать вовремя",
            "BY_ADMIN", "заказ отменён оператором",
            "TRIP_CANCELLED", "рейс отменён");

    private EmailTexts() {}

    static Mail confirmed(NotificationMessages.Confirmed p) {
        String departure = departure(p.departureAt());
        String currency = currency(p.currency());
        String subject = "Заказ №" + shortId(p.orderId()) + " подтверждён: "
                + p.fromStation() + " → " + p.toStation() + ", " + departure;

        StringBuilder b = new StringBuilder();
        b.append("Здравствуйте!\n\nВаш заказ оплачен, билеты оформлены.\n\n");
        b.append("Заказ: ").append(p.orderId()).append('\n');
        b.append("Поезд: ").append(p.trainNumber()).append('\n');
        b.append("Маршрут: ").append(p.fromStation()).append(" → ").append(p.toStation()).append('\n');
        b.append("Отправление: ").append(departure).append(" (время минское)\n\n");
        b.append("Билеты:\n");
        int i = 1;
        for (NotificationMessages.TicketInfo t : p.tickets()) {
            b.append(i++).append(". ").append(t.ticketNumber())
                    .append(" — вагон ").append(t.carriage())
                    .append(", место ").append(t.seat())
                    .append(" (").append(CARRIAGE.getOrDefault(t.carriageType(), String.valueOf(t.carriageType()))).append("), ")
                    .append(t.passenger()).append(", ").append(money(t.price(), currency)).append('\n');
        }
        b.append("\nИтого: ").append(money(p.totalAmount(), currency)).append("\n\n");
        b.append("При посадке предъявите документ, указанный в билете.\nПриятной поездки!\n");
        return new Mail(subject, b.toString());
    }

    static Mail cancelled(NotificationMessages.Cancelled p) {
        String reason = p.reason() == null || p.reason().isBlank() ? "по техническим причинам"
                : REASONS.getOrDefault(p.reason(), "по техническим причинам (" + p.reason() + ")");
        String subject = "Заказ №" + shortId(p.orderId()) + " отменён";

        String body = "Здравствуйте!\n\n"
                + "Ваш заказ " + p.orderId() + " отменён.\n"
                + "Причина: " + reason + ".\n\n"
                + "Если деньги за заказ уже были списаны, они будут возвращены автоматически.\n"
                + "Сроки зачисления зависят от вашего банка.\n";
        return new Mail(subject, body);
    }

    static Mail refunded(NotificationMessages.Refunded p) {
        String subject = "Возврат по заказу №" + shortId(p.orderId());
        String body = "Здравствуйте!\n\n"
                + "По заказу " + p.orderId() + " оформлен возврат: " + money(p.amount(), currency(p.currency())) + ".\n"
                + "Деньги будут зачислены тем же способом, которым вы платили.\n"
                + "Сроки зачисления зависят от вашего банка.\n";
        return new Mail(subject, body);
    }

    private static String departure(String iso) {
        return DATE_TIME.format(Instant.parse(iso).atZone(ZONE));
    }

    private static String money(BigDecimal amount, String currency) {
        BigDecimal value = amount == null ? BigDecimal.ZERO : amount;
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString() + " " + currency;
    }

    private static String currency(String currency) {
        return currency == null || currency.isBlank() ? "BYN" : currency;
    }

    private static String shortId(UUID id) {
        return id.toString().substring(0, 8);
    }
}
