package pe.omvital.oms.pagos.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

@Entity
@Table(schema = "pagos", name = "cash_transaction")
public class CashTransaction {
    public static final String INFLOW = "INFLOW", OUTFLOW = "OUTFLOW", ACTIVE = "ACTIVE", ANNULLED = "ANNULLED";
    public static final Set<String> METHODS = Set.of("CASH", "YAPE", "PLIN", "TRANSFER");
    /** Categorías de egreso operativo registrables desde mostrador (IGU-PAG-0001-SEL-0001). */
    public static final Set<String> OPERATING_OUTFLOW = Set.of("INSUMOS", "LIMPIEZA", "MOVILIDAD", "MANTENIMIENTO", "REFRIGERIO", "UTILES", "OTROS");
    public static final Set<String> MANUAL_INFLOW = Set.of("EVALUACION", "VENTA_PRODUCTO", "OTROS_INGRESOS");
    /** Categorías generadas por el propio sistema: no se anulan desde la caja. */
    public static final Set<String> SYSTEM = Set.of("ABONO_INICIAL", "CUOTA", "COMISION", "GASTO_FIJO");

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "sede_id") public Long sedeId;
    public String type;
    public BigDecimal amount;
    @Column(name = "payment_method") public String paymentMethod;
    public String category;
    public String description;
    @Column(name = "transaction_date") public LocalDate transactionDate;
    @Column(name = "created_at") public LocalDateTime createdAt = LocalDateTime.now();
    @Column(name = "created_by") public String createdBy;
    public String status = ACTIVE;

    public static CashTransaction of(String type, long sedeId, BigDecimal amount, String method, String category,
                                     String description, LocalDate date, String by) {
        CashTransaction t = new CashTransaction();
        t.type = type;
        t.sedeId = sedeId;
        t.amount = amount;
        t.paymentMethod = method;
        t.category = category;
        t.description = description;
        t.transactionDate = date;
        t.createdBy = by;
        return t;
    }

    public boolean isActive() { return ACTIVE.equals(status); }
}
