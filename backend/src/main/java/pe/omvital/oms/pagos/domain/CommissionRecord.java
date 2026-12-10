package pe.omvital.oms.pagos.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(schema = "pagos", name = "commission_record")
public class CommissionRecord {
    public static final String PENDING = "PENDING", PAID = "PAID", ANNULLED = "ANNULLED";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "referrer_id") public Long referrerId;
    @Column(name = "sale_id") public Long saleId;
    @Column(name = "cash_transaction_id") public Long cashTransactionId;
    @Column(name = "sede_id") public Long sedeId;
    public BigDecimal amount;
    @Column(name = "commission_date") public LocalDate commissionDate;
    public String status = PENDING;
}
