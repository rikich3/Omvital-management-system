package pe.omvital.oms.reportes.domain;

import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public final class ReportPorts {
    private ReportPorts() {}

    /** ReportRepositoryPort: INSERT-only. No expone update ni delete. */
    public interface ReportRepositoryPort {
        MonthlyStats save(MonthlyStats s);
        boolean existsByYearAndMonth(int year, int month);
        List<MonthlyStats> findAllByOrderByYearDescMonthDesc();
        Optional<MonthlyStats> findById(Long id);
    }

    /** CrossSchemaReaderPort: lectura estricta (Read-Only) de pagos y clinico vía vistas SQL. */
    public interface CrossSchemaReaderPort {
        record MonthAggregate(int patients, int packages, BigDecimal income, BigDecimal igv, BigDecimal discounts,
                              BigDecimal commissionsPaid, BigDecimal fixedExpenses, Integer peakDay) {}
        record MethodTotal(String method, BigDecimal inflow, BigDecimal outflow) {}
        record BranchTotal(long sedeId, String sedeName, BigDecimal inflow, BigDecimal outflow, int sales) {}
        record CategoryTotal(String type, String category, BigDecimal amount) {}

        MonthAggregate month(int year, int month);
        List<ProductionPeakAnalytics.DayPoint> daily(LocalDate from, LocalDate to, Long sedeId);
        List<MethodTotal> byMethod(LocalDate from, LocalDate to, Long sedeId);
        List<BranchTotal> byBranch(LocalDate from, LocalDate to);
        List<CategoryTotal> byCategory(LocalDate from, LocalDate to, Long sedeId);
        BigDecimal outstandingDebt(Long sedeId);
        int distinctPatientsWithSales(LocalDate from, LocalDate to, Long sedeId);
    }

    /** ExportFilePort: genera Excel / PDF descargables del consolidado mensual. */
    public interface ExportFilePort {
        void xlsx(MonthlyStats s, OutputStream out);
        void pdf(MonthlyStats s, OutputStream out);
    }
}
