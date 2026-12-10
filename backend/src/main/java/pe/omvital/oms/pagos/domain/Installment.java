package pe.omvital.oms.pagos.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Deuda programada (cuota). El cobro real vive en InstallmentPayment. */
@Entity
@Table(schema = "pagos", name = "installment")
public class Installment {
    public static final String PENDING = "PENDING", PAID = "PAID", ANNULLED = "ANNULLED";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "sale_id") public Long saleId;
    public int number;
    public BigDecimal amount;
    @Column(name = "paid_amount") public BigDecimal paidAmount = BigDecimal.ZERO;
    @Column(name = "due_date") public LocalDate dueDate;
    @Column(name = "is_initial_payment") public boolean initialPayment;
    public String status = PENDING;

    public BigDecimal remaining() { return amount.subtract(paidAmount); }
    public boolean isOverdue(LocalDate today) { return PENDING.equals(status) && dueDate.isBefore(today); }
}
