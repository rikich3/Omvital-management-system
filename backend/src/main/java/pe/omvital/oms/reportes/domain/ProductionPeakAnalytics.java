package pe.omvital.oms.reportes.domain;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;

/** Análisis de picos de producción en RAM (Java puro, sin persistencia). EDU-0022. */
public final class ProductionPeakAnalytics {
    private ProductionPeakAnalytics() {}

    public record DayPoint(LocalDate date, BigDecimal income, int sales, int newPatients) {}
    public record WeekdayAvg(DayOfWeek day, BigDecimal avgIncome, double avgSales) {}
    public record Result(List<DayPoint> series, List<DayPoint> peaks, List<DayPoint> lows, List<WeekdayAvg> byWeekday,
                         BigDecimal totalIncome, int totalSales, int totalNewPatients, BigDecimal avgDailyIncome) {}

    public static Result analyze(List<DayPoint> series) {
        List<DayPoint> working = series.stream().filter(d -> d.income().signum() > 0 || d.sales() > 0).toList();
        Comparator<DayPoint> byIncome = Comparator.comparing(DayPoint::income);
        List<DayPoint> peaks = working.stream().sorted(byIncome.reversed()).limit(3).toList();
        List<DayPoint> lows = working.stream().sorted(byIncome).limit(3).toList();
        Map<DayOfWeek, List<DayPoint>> grouped = new EnumMap<>(DayOfWeek.class);
        for (DayPoint d : series) grouped.computeIfAbsent(d.date().getDayOfWeek(), k -> new ArrayList<>()).add(d);
        List<WeekdayAvg> wd = new ArrayList<>();
        grouped.forEach((day, list) -> {
            BigDecimal sum = list.stream().map(DayPoint::income).reduce(BigDecimal.ZERO, BigDecimal::add);
            double sales = list.stream().mapToInt(DayPoint::sales).average().orElse(0);
            wd.add(new WeekdayAvg(day, sum.divide(BigDecimal.valueOf(list.size()), 2, java.math.RoundingMode.HALF_UP), Math.round(sales * 10) / 10.0));
        });
        BigDecimal total = series.stream().map(DayPoint::income).reduce(BigDecimal.ZERO, BigDecimal::add);
        int sales = series.stream().mapToInt(DayPoint::sales).sum();
        int pts = series.stream().mapToInt(DayPoint::newPatients).sum();
        BigDecimal avg = series.isEmpty() ? BigDecimal.ZERO : total.divide(BigDecimal.valueOf(series.size()), 2, java.math.RoundingMode.HALF_UP);
        return new Result(series, peaks, lows, wd, total, sales, pts, avg);
    }
}
