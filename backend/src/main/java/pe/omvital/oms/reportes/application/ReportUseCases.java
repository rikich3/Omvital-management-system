package pe.omvital.oms.reportes.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.reportes.domain.MonthlyStats;
import pe.omvital.oms.reportes.domain.ProductionPeakAnalytics;
import pe.omvital.oms.reportes.domain.ReportPorts.*;
import pe.omvital.oms.shared.domain.Clock;
import pe.omvital.oms.shared.domain.DomainException;

import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Casos de uso de Reportes (acceso exclusivo de Gerencia):
 * GenerateMonthlyReportUC (EDU-0007), CustomQueryUseCase (efímero en RAM) y ChartAnalyticsUseCase (EDU-0022).
 */
@Service
public class ReportUseCases {
    private final ReportRepositoryPort reports;
    private final CrossSchemaReaderPort reader;
    private final ExportFilePort files;

    public ReportUseCases(ReportRepositoryPort reports, CrossSchemaReaderPort reader, ExportFilePort files) {
        this.reports = reports;
        this.reader = reader;
        this.files = files;
    }

    // ------------------------------------------------ ESP-REP-0001: generar consolidado inmutable
    @Transactional
    public MonthlyStats generate(int year, int month, String by) {
        if (month < 1 || month > 12) throw DomainException.badRequest("REP-0400", "Mes inválido");
        YearMonth ym = YearMonth.of(year, month);
        if (!ym.isBefore(YearMonth.now(Clock.ZONE)))
            throw DomainException.conflict("REP-0409", "Solo se consolidan meses cerrados: " + ym + " aún está en curso");
        if (reports.existsByYearAndMonth(year, month))
            throw DomainException.conflict("IGU-REP-0001-MSG-0002", "El reporte mensual del periodo ya fue generado");
        CrossSchemaReaderPort.MonthAggregate a = reader.month(year, month);
        MonthlyStats s = new MonthlyStats();
        s.year = year;
        s.month = month;
        s.totalPatients = a.patients();
        s.totalPackagesSold = a.packages();
        s.totalIncome = a.income();
        s.totalIgv = a.igv();
        s.totalDiscounts = a.discounts();
        s.totalCommissionsPaid = a.commissionsPaid();
        s.totalFixedExpenses = a.fixedExpenses();
        s.netIncome = a.income().subtract(a.igv()).subtract(a.commissionsPaid()).subtract(a.fixedExpenses());
        s.peakDay = a.peakDay();
        s.generatedAt = Clock.now();
        s.generatedBy = by;
        return reports.save(s);
    }

    /** Vista previa sin persistir (ayuda a la gerencia antes de consolidar). */
    @Transactional(readOnly = true)
    public CrossSchemaReaderPort.MonthAggregate preview(int year, int month) { return reader.month(year, month); }

    // ------------------------------------------------ ESP-REP-0002: listar / ver detalle
    @Transactional(readOnly = true)
    public List<MonthlyStats> list() { return reports.findAllByOrderByYearDescMonthDesc(); }

    @Transactional(readOnly = true)
    public MonthlyStats get(long id) {
        return reports.findById(id).orElseThrow(() -> DomainException.notFound("IGU-REP-0002-MSG-0002", "Ocurrió un error al exportar el reporte"));
    }

    // ------------------------------------------------ ESP-REP-0003: exportar
    @Transactional(readOnly = true)
    public void export(long id, String format, OutputStream out) {
        MonthlyStats s = get(id);
        if ("pdf".equalsIgnoreCase(format)) files.pdf(s, out); else files.xlsx(s, out);
    }

    // ------------------------------------------------ ESP-REP-0004/0005: picos de producción (RAM)
    @Transactional(readOnly = true)
    public ProductionPeakAnalytics.Result analytics(LocalDate from, LocalDate to, Long sedeId) {
        validateRange(from, to, "IGU-REP-0004-MSG-0004");
        if (ChronoUnit.DAYS.between(from, to) > 400) throw DomainException.badRequest("IGU-REP-0004-MSG-0004", "El rango máximo es de 13 meses");
        return ProductionPeakAnalytics.analyze(reader.daily(from, to, sedeId));
    }

    // ------------------------------------------------ ESP-REP-0007/0008: reporte personalizado efímero
    public record CustomReport(LocalDate from, LocalDate to, BigDecimal totalIncome, BigDecimal totalOutflow, BigDecimal net,
                               int salesCount, int patients, List<CrossSchemaReaderPort.MethodTotal> byMethod,
                               List<CrossSchemaReaderPort.BranchTotal> byBranch, List<CrossSchemaReaderPort.CategoryTotal> byCategory,
                               LocalDate generatedOn, boolean temporary) {}

    @Transactional(readOnly = true)
    public CustomReport custom(LocalDate from, LocalDate to, Long sedeId) {
        validateRange(from, to, "IGU-REP-0003-MSG-0002");
        var methods = reader.byMethod(from, to, sedeId);
        BigDecimal in = methods.stream().map(CrossSchemaReaderPort.MethodTotal::inflow).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal out = methods.stream().map(CrossSchemaReaderPort.MethodTotal::outflow).reduce(BigDecimal.ZERO, BigDecimal::add);
        var branches = reader.byBranch(from, to).stream().filter(b -> sedeId == null || b.sedeId() == sedeId).toList();
        int sales = branches.stream().mapToInt(CrossSchemaReaderPort.BranchTotal::sales).sum();
        return new CustomReport(from, to, in, out, in.subtract(out), sales, reader.distinctPatientsWithSales(from, to, sedeId),
                methods, branches, reader.byCategory(from, to, sedeId), Clock.today(), true);
    }

    // ------------------------------------------------ Tablero gerencial del día
    public record Dashboard(BigDecimal incomeToday, BigDecimal outflowToday, int salesToday, BigDecimal incomeMonth,
                            BigDecimal incomeLastMonthSamePeriod, int salesMonth, int newPatientsMonth, BigDecimal outstandingDebt,
                            List<ProductionPeakAnalytics.DayPoint> last14, List<CrossSchemaReaderPort.BranchTotal> branchesMonth) {}

    @Transactional(readOnly = true)
    public Dashboard dashboard(Long sedeId) {
        LocalDate today = Clock.today();
        LocalDate monthStart = today.withDayOfMonth(1);
        var month = reader.daily(monthStart, today, sedeId);
        LocalDate prevStart = monthStart.minusMonths(1);
        LocalDate prevEnd = prevStart.plusDays(today.getDayOfMonth() - 1L).isAfter(monthStart.minusDays(1)) ? monthStart.minusDays(1) : prevStart.plusDays(today.getDayOfMonth() - 1L);
        var prev = reader.daily(prevStart, prevEnd, sedeId);
        var last14 = reader.daily(today.minusDays(13), today, sedeId);
        var todayMethods = reader.byMethod(today, today, sedeId);
        BigDecimal inToday = todayMethods.stream().map(CrossSchemaReaderPort.MethodTotal::inflow).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal outToday = todayMethods.stream().map(CrossSchemaReaderPort.MethodTotal::outflow).reduce(BigDecimal.ZERO, BigDecimal::add);
        var todayPoint = last14.get(last14.size() - 1);
        return new Dashboard(inToday, outToday, todayPoint.sales(),
                sum(month), sum(prev), month.stream().mapToInt(ProductionPeakAnalytics.DayPoint::sales).sum(),
                month.stream().mapToInt(ProductionPeakAnalytics.DayPoint::newPatients).sum(), reader.outstandingDebt(sedeId),
                last14, reader.byBranch(monthStart, today));
    }

    private static BigDecimal sum(List<ProductionPeakAnalytics.DayPoint> pts) {
        return pts.stream().map(ProductionPeakAnalytics.DayPoint::income).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static void validateRange(LocalDate from, LocalDate to, String code) {
        if (from == null || to == null || from.isAfter(to)) throw DomainException.badRequest(code, "El rango de fechas es inválido");
    }
}
