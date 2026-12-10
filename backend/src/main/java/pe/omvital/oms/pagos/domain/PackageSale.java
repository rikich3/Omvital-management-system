package pe.omvital.oms.pagos.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(schema = "pagos", name = "package_sale")
public class PackageSale {
    public static final String PENDING = "PENDING", PAID = "PAID", ANNULLED = "ANNULLED";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "patient_id") public Long patientId;
    @Column(name = "sede_id") public Long sedeId;
    @Column(name = "referrer_id") public Long referrerId;
    @Column(name = "package_name") public String packageName;
    public int sessions;
    @Column(name = "sale_date") public LocalDate saleDate;
    @Column(name = "base_price") public BigDecimal basePrice;
    @Column(name = "igv_amount") public BigDecimal igvAmount;
    @Column(name = "discount_amount") public BigDecimal discountAmount;
    public BigDecimal total;
    @Column(name = "informed_consent_signed") public boolean informedConsentSigned;
    public String status = PENDING;
    @Column(name = "created_by") public String createdBy;
    @Column(name = "created_at") public LocalDateTime createdAt = LocalDateTime.now();
}
