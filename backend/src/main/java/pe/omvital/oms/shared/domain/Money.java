package pe.omvital.oms.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Utilidades de dinero en soles (S/) con 2 decimales, redondeo bancario estándar HALF_UP. */
public final class Money {
    private Money() {}

    public static BigDecimal of(BigDecimal v) {
        return v == null ? BigDecimal.ZERO.setScale(2) : v.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal of(String v) { return of(new BigDecimal(v)); }

    public static boolean positive(BigDecimal v) { return v != null && v.signum() > 0; }

    public static BigDecimal zero() { return BigDecimal.ZERO.setScale(2); }
}
