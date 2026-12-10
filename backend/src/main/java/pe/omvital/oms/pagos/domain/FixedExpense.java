package pe.omvital.oms.pagos.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

/** Obligación fija mensual (EDU-0021). Impacta la caja solo al desembolsarse. */
@Entity
@Table(schema = "pagos", name = "fixed_expense")
public class FixedExpense {
    public static final Set<String> CATEGORIES = Set.of("ALQUILER", "SUELDOS", "HONORARIOS", "SERVICIOS", "OTROS");
    public static final String ACTIVE = "ACTIVE", ANNULLED = "ANNULLED";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "sede_id") public Long sedeId;
    @Column(name = "cash_transaction_id") public Long cashTransactionId;
    public String category;
    public String description;
    public BigDecimal amount;
    public LocalDate period;
    @Column(name = "is_paid") public boolean paid;
    @Column(name = "paid_at") public LocalDate paidAt;
    public String status = ACTIVE;
}
