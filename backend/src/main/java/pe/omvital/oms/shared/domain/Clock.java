package pe.omvital.oms.shared.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Hora oficial de la clínica (Arequipa usa la zona America/Lima). */
public final class Clock {
    public static final ZoneId ZONE = ZoneId.of("America/Lima");
    private Clock() {}
    public static LocalDate today() { return LocalDate.now(ZONE); }
    public static LocalDateTime now() { return LocalDateTime.now(ZONE); }
}
