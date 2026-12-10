package pe.omvital.oms.pagos.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(schema = "pagos", name = "installment_payment")
public class InstallmentPayment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "installment_id") public Long installmentId;
    @Column(name = "cash_transaction_id") public Long cashTransactionId;
    public BigDecimal amount;
    @Column(name = "payment_date") public LocalDate paymentDate;
    @Column(name = "payment_method") public String paymentMethod;
}
