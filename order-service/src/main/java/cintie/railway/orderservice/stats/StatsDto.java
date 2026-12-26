package cintie.railway.orderservice.stats;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class StatsDto {
    private StatsDto() {}

    public record DayRevenue(LocalDate day, long orders, BigDecimal revenue) {}

    public record RouteStat(String from, String to, long orders, BigDecimal revenue) {}

    public record Response(LocalDate from, LocalDate to, long ordersTotal, Map<String, Long> byStatus,
                           BigDecimal revenue, long ticketsSold,
                           List<DayRevenue> revenueByDay, List<RouteStat> topRoutes) {}
}
