package pe.omvital.oms.personal.domain;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.*;

/**
 * Regla laboral OmVital (Java puro): un empleado no puede tener turnos solapados y, si rota
 * entre sedes el mismo día, debe haber un margen mínimo de traslado (45 min por defecto).
 */
public final class ShiftPolicy {
    private ShiftPolicy() {}

    public record Slot(Long id, long branchId, Set<DayOfWeek> days, LocalTime start, LocalTime end) {}

    public static Optional<Slot> findConflict(Slot candidate, Collection<Slot> existing, int interBranchMarginMinutes) {
        for (Slot s : existing) {
            if (candidate.id() != null && candidate.id().equals(s.id())) continue;
            if (Collections.disjoint(candidate.days(), s.days())) continue;
            int margin = s.branchId() == candidate.branchId() ? 0 : interBranchMarginMinutes;
            boolean clash = candidate.start().isBefore(s.end().plusMinutes(margin))
                    && s.start().isBefore(candidate.end().plusMinutes(margin));
            if (clash) return Optional.of(s);
        }
        return Optional.empty();
    }
}
