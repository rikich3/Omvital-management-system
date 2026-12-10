package pe.omvital.oms.pagos.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

/** Derivador: promotor externo (S/ 25 por paciente) o médico traumatólogo aliado (liquidación mensual). */
@Entity
@Table(schema = "pagos", name = "referrer")
public class Referrer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name;
    public String type;
    @Column(name = "payment_info") public String paymentInfo;
    @Column(name = "default_commission_amount") public BigDecimal defaultCommissionAmount;
    public boolean active = true;
}
