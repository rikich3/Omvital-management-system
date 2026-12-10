package pe.omvital.oms.reportes.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Consolidado mensual oficial. Inmutable: sin UPDATE/DELETE (también lo impide un trigger en BD). */
@Entity
@Immutable
@Table(schema = "reportes", name = "monthly_stats")
public class MonthlyStats {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public int year;
    public int month;
    @Column(name = "total_patients") public int totalPatients;
    @Column(name = "total_packages_sold") public int totalPackagesSold;
    @Column(name = "total_income") public BigDecimal totalIncome;
    @Column(name = "total_igv") public BigDecimal totalIgv;
    @Column(name = "total_discounts") public BigDecimal totalDiscounts;
    @Column(name = "total_commissions_paid") public BigDecimal totalCommissionsPaid;
    @Column(name = "total_fixed_expenses") public BigDecimal totalFixedExpenses;
    @Column(name = "net_income") public BigDecimal netIncome;
    @Column(name = "peak_day") public Integer peakDay;
    @Column(name = "generated_at") public LocalDateTime generatedAt;
    @Column(name = "generated_by") public String generatedBy;
}
