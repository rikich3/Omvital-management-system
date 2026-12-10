package pe.omvital.oms;

import org.junit.jupiter.api.Test;
import pe.omvital.oms.pagos.domain.PricingPolicy;
import pe.omvital.oms.personal.domain.ShiftPolicy;
import pe.omvital.oms.personal.domain.TardinessPolicy;
import pe.omvital.oms.shared.domain.DomainException;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;

import static java.time.DayOfWeek.*;
import static org.junit.jupiter.api.Assertions.*;

class DomainRulesTest {
    private final PricingPolicy pricing = new PricingPolicy(new BigDecimal("0.18"), new BigDecimal("25"), new BigDecimal("50"));

    @Test
    void paqueteConIgvYDescuentoDelMismoDia() {
        var b = pricing.price(new BigDecimal("600"), true, true);
        assertEquals(new BigDecimal("108.00"), b.igv());
        assertEquals(new BigDecimal("25.00"), b.discount());
        assertEquals(new BigDecimal("683.00"), b.total());
    }

    @Test
    void paqueteSinIgvNiDescuento() {
        assertEquals(new BigDecimal("600.00"), pricing.price(new BigDecimal("600"), false, false).total());
    }

    @Test
    void abonoInicialMinimoDe50() {
        var ex = assertThrows(DomainException.class, () -> pricing.validateInitialPayment(new BigDecimal("49.99"), new BigDecimal("683")));
        assertEquals(400, ex.status());
        assertDoesNotThrow(() -> pricing.validateInitialPayment(new BigDecimal("50"), new BigDecimal("683")));
        assertThrows(DomainException.class, () -> pricing.validateInitialPayment(new BigDecimal("700"), new BigDecimal("683")));
    }

    @Test
    void precioBaseInvalido() {
        assertThrows(DomainException.class, () -> pricing.price(BigDecimal.ZERO, true, false));
    }

    private static ShiftPolicy.Slot slot(Long id, long branch, String from, String to) {
        return new ShiftPolicy.Slot(id, branch, EnumSet.of(MONDAY, WEDNESDAY), LocalTime.parse(from), LocalTime.parse(to));
    }

    @Test
    void turnosSolapadosEnLaMismaSede() {
        var existing = List.of(slot(1L, 1, "08:00", "13:00"));
        assertTrue(ShiftPolicy.findConflict(slot(null, 1, "12:00", "16:00"), existing, 45).isPresent());
        assertTrue(ShiftPolicy.findConflict(slot(null, 1, "13:00", "18:00"), existing, 45).isEmpty(), "turnos contiguos en la misma sede son válidos");
    }

    @Test
    void margenDe45MinutosEntreSedes() {
        var existing = List.of(slot(1L, 1, "08:00", "13:00"));
        assertTrue(ShiftPolicy.findConflict(slot(null, 2, "13:30", "18:00"), existing, 45).isPresent(), "solo 30 min de traslado");
        assertTrue(ShiftPolicy.findConflict(slot(null, 2, "13:45", "18:00"), existing, 45).isEmpty());
    }

    @Test
    void diasDistintosNoChocan() {
        var existing = List.of(new ShiftPolicy.Slot(1L, 1, EnumSet.of(TUESDAY), LocalTime.of(8, 0), LocalTime.of(13, 0)));
        assertTrue(ShiftPolicy.findConflict(slot(null, 1, "08:00", "13:00"), existing, 45).isEmpty());
    }

    @Test
    void edicionNoChocaConsigoMisma() {
        var existing = List.of(slot(7L, 1, "08:00", "13:00"));
        assertTrue(ShiftPolicy.findConflict(slot(7L, 1, "09:00", "14:00"), existing, 45).isEmpty());
    }

    @Test
    void toleranciaDeDiezMinutos() {
        LocalTime start = LocalTime.of(8, 0);
        assertEquals(0, TardinessPolicy.tardinessMinutes(start, LocalTime.of(8, 10), 10));
        assertEquals(11, TardinessPolicy.tardinessMinutes(start, LocalTime.of(8, 11), 10));
        assertEquals(0, TardinessPolicy.tardinessMinutes(start, LocalTime.of(7, 50), 10));
    }
}
