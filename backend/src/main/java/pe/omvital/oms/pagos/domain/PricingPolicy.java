package pe.omvital.oms.pagos.domain;

import pe.omvital.oms.shared.domain.DomainException;
import pe.omvital.oms.shared.domain.Money;

import java.math.BigDecimal;

/**
 * Reglas de precio de paquetes (Java puro): +18% IGV sobre el precio base, -S/ 25 si el paciente
 * pasó evaluación el mismo día, y abono inicial mínimo de S/ 50 (sin superar el total).
 */
public final class PricingPolicy {
    private final BigDecimal igvRate;
    private final BigDecimal sameDayDiscount;
    private final BigDecimal minInitialPayment;

    public PricingPolicy(BigDecimal igvRate, BigDecimal sameDayDiscount, BigDecimal minInitialPayment) {
        this.igvRate = igvRate;
        this.sameDayDiscount = sameDayDiscount;
        this.minInitialPayment = minInitialPayment;
    }

    public record Breakdown(BigDecimal base, BigDecimal igv, BigDecimal discount, BigDecimal total) {}

    public Breakdown price(BigDecimal basePrice, boolean applyIgv, boolean applyDiscount) {
        if (!Money.positive(basePrice)) throw DomainException.badRequest("MSG-PAG-0000", "Estructura de datos inválida: el precio base debe ser mayor a cero");
        BigDecimal base = Money.of(basePrice);
        BigDecimal igv = applyIgv ? Money.of(base.multiply(igvRate)) : Money.zero();
        BigDecimal discount = applyDiscount ? Money.of(sameDayDiscount) : Money.zero();
        BigDecimal total = Money.of(base.add(igv).subtract(discount));
        if (total.signum() <= 0) throw DomainException.badRequest("MSG-PAG-0009", "El descuento no puede dejar el paquete en cero");
        return new Breakdown(base, igv, discount, total);
    }

    public void validateInitialPayment(BigDecimal initial, BigDecimal total) {
        if (initial == null || initial.compareTo(minInitialPayment) < 0)
            throw DomainException.badRequest("MSG-PAG-0010", "El abono inicial debe ser igual o mayor a S/ " + Money.of(minInitialPayment));
        if (initial.compareTo(total) > 0)
            throw DomainException.badRequest("MSG-PAG-0011", "El abono inicial no puede superar el total del paquete (S/ " + total + ")");
    }

    public BigDecimal minInitialPayment() { return minInitialPayment; }
    public BigDecimal sameDayDiscount() { return sameDayDiscount; }
    public BigDecimal igvRate() { return igvRate; }
}
