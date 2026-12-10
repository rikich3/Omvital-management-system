package pe.omvital.oms.personal.domain;

import java.time.Duration;
import java.time.LocalTime;

/** Tolerancia de 10 minutos: dentro de la tolerancia no se registra tardanza. */
public final class TardinessPolicy {
    private TardinessPolicy() {}

    public static int tardinessMinutes(LocalTime shiftStart, LocalTime clockIn, int toleranceMinutes) {
        if (shiftStart == null || clockIn == null || !clockIn.isAfter(shiftStart)) return 0;
        long late = Duration.between(shiftStart, clockIn).toMinutes();
        return late > toleranceMinutes ? (int) late : 0;
    }
}
