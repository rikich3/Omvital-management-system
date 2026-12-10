package pe.omvital.oms.reportes.infrastructure;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.reportes.domain.ProductionPeakAnalytics.DayPoint;
import pe.omvital.oms.reportes.domain.ReportPorts.CrossSchemaReaderPort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/**
 * SqlCrossSchemaReadAdp: SOLO lectura sobre las vistas reportes.v_* (que proyectan pagos/clinico).
 * Todas las consultas corren en transacciones read-only.
 */
@Component
@Transactional(readOnly = true)
class SqlCrossSchemaReadAdapter implements CrossSchemaReaderPort {
    private final NamedParameterJdbcTemplate jdbc;

    SqlCrossSchemaReadAdapter(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static BigDecimal bd(Object o) { return o == null ? BigDecimal.ZERO.setScale(2) : new BigDecimal(o.toString()).setScale(2, java.math.RoundingMode.HALF_UP); }

    @Override
    public MonthAggregate month(int year, int month) {
        LocalDate from = LocalDate.of(year, month, 1);
        LocalDate to = from.plusMonths(1).minusDays(1);
        var p = new MapSqlParameterSource("from", from).addValue("to", to);
        Map<String, Object> s = jdbc.queryForMap("""
                SELECT COUNT(DISTINCT patient_id) AS patients, COUNT(*) AS packages, SUM(total) AS income,
                       SUM(igv_amount) AS igv, SUM(discount_amount) AS discounts
                  FROM reportes.v_sales WHERE sale_date BETWEEN :from AND :to
                """, p);
        BigDecimal comm = jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM reportes.v_commissions_paid WHERE paid_date BETWEEN :from AND :to", p, BigDecimal.class);
        BigDecimal fixed = jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM reportes.v_fixed_paid WHERE period = :from", p, BigDecimal.class);
        List<Integer> peak = jdbc.queryForList("""
                SELECT EXTRACT(DAY FROM transaction_date)::int FROM reportes.v_cash
                 WHERE type = 'INFLOW' AND transaction_date BETWEEN :from AND :to
                 GROUP BY transaction_date ORDER BY SUM(amount) DESC LIMIT 1
                """, p, Integer.class);
        return new MonthAggregate(((Number) s.get("patients")).intValue(), ((Number) s.get("packages")).intValue(),
                bd(s.get("income")), bd(s.get("igv")), bd(s.get("discounts")), bd(comm), bd(fixed), peak.isEmpty() ? null : peak.get(0));
    }

    @Override
    public List<DayPoint> daily(LocalDate from, LocalDate to, Long sedeId) {
        var p = new MapSqlParameterSource("from", from).addValue("to", to).addValue("sede", sedeId);
        return jdbc.query("""
                WITH days AS (SELECT generate_series(CAST(:from AS date), CAST(:to AS date), interval '1 day')::date AS d)
                SELECT d,
                       COALESCE((SELECT SUM(amount) FROM reportes.v_cash c WHERE c.type = 'INFLOW' AND c.transaction_date = d
                                  AND (CAST(:sede AS bigint) IS NULL OR c.sede_id = :sede)), 0) AS income,
                       (SELECT COUNT(*) FROM reportes.v_sales s WHERE s.sale_date = d AND (CAST(:sede AS bigint) IS NULL OR s.sede_id = :sede)) AS sales,
                       (SELECT COUNT(*) FROM reportes.v_new_patients n WHERE n.created_date = d AND (CAST(:sede AS bigint) IS NULL OR n.sede_id = :sede)) AS pts
                  FROM days ORDER BY d
                """, p, (rs, i) -> new DayPoint(rs.getDate("d").toLocalDate(), bd(rs.getBigDecimal("income")), rs.getInt("sales"), rs.getInt("pts")));
    }

    @Override
    public List<MethodTotal> byMethod(LocalDate from, LocalDate to, Long sedeId) {
        var p = new MapSqlParameterSource("from", from).addValue("to", to).addValue("sede", sedeId);
        return jdbc.query("""
                SELECT payment_method,
                       SUM(CASE WHEN type = 'INFLOW' THEN amount ELSE 0 END) AS inflow,
                       SUM(CASE WHEN type = 'OUTFLOW' THEN amount ELSE 0 END) AS outflow
                  FROM reportes.v_cash
                 WHERE transaction_date BETWEEN :from AND :to AND (CAST(:sede AS bigint) IS NULL OR sede_id = :sede)
                 GROUP BY payment_method ORDER BY inflow DESC
                """, p, (rs, i) -> new MethodTotal(rs.getString(1), bd(rs.getBigDecimal(2)), bd(rs.getBigDecimal(3))));
    }

    @Override
    public List<BranchTotal> byBranch(LocalDate from, LocalDate to) {
        var p = new MapSqlParameterSource("from", from).addValue("to", to);
        return jdbc.query("""
                SELECT b.id, b.name,
                       COALESCE((SELECT SUM(amount) FROM reportes.v_cash c WHERE c.sede_id = b.id AND c.type = 'INFLOW' AND c.transaction_date BETWEEN :from AND :to), 0) AS inflow,
                       COALESCE((SELECT SUM(amount) FROM reportes.v_cash c WHERE c.sede_id = b.id AND c.type = 'OUTFLOW' AND c.transaction_date BETWEEN :from AND :to), 0) AS outflow,
                       (SELECT COUNT(*) FROM reportes.v_sales s WHERE s.sede_id = b.id AND s.sale_date BETWEEN :from AND :to) AS sales
                  FROM personal.branch b WHERE b.active ORDER BY b.id
                """, p, (rs, i) -> new BranchTotal(rs.getLong(1), rs.getString(2), bd(rs.getBigDecimal(3)), bd(rs.getBigDecimal(4)), rs.getInt(5)));
    }

    @Override
    public List<CategoryTotal> byCategory(LocalDate from, LocalDate to, Long sedeId) {
        var p = new MapSqlParameterSource("from", from).addValue("to", to).addValue("sede", sedeId);
        return jdbc.query("""
                SELECT type, category, SUM(amount) FROM reportes.v_cash
                 WHERE transaction_date BETWEEN :from AND :to AND (CAST(:sede AS bigint) IS NULL OR sede_id = :sede)
                 GROUP BY type, category ORDER BY type, SUM(amount) DESC
                """, p, (rs, i) -> new CategoryTotal(rs.getString(1), rs.getString(2), bd(rs.getBigDecimal(3))));
    }

    @Override
    public BigDecimal outstandingDebt(Long sedeId) {
        var p = new MapSqlParameterSource("sede", sedeId);
        return bd(jdbc.queryForObject("SELECT COALESCE(SUM(balance),0) FROM reportes.v_debt WHERE (CAST(:sede AS bigint) IS NULL OR sede_id = :sede)", p, BigDecimal.class));
    }

    @Override
    public int distinctPatientsWithSales(LocalDate from, LocalDate to, Long sedeId) {
        var p = new MapSqlParameterSource("from", from).addValue("to", to).addValue("sede", sedeId);
        Integer n = jdbc.queryForObject("SELECT COUNT(DISTINCT patient_id) FROM reportes.v_sales WHERE sale_date BETWEEN :from AND :to AND (CAST(:sede AS bigint) IS NULL OR sede_id = :sede)", p, Integer.class);
        return n == null ? 0 : n;
    }
}
