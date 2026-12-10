package pe.omvital.oms.personal.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.personal.domain.*;
import pe.omvital.oms.personal.domain.PersonalRepositories.*;
import pe.omvital.oms.shared.domain.DomainException;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.*;

/** Turnos rotativos no solapados entre sedes (EDU-0017). ESP-PER-0016, 0017 y 0037. */
@Service
@Transactional
public class ShiftService {
    private final ShiftRepository shifts;
    private final EmployeeRepository employees;
    private final BranchRepository branches;
    private final int margin;

    public ShiftService(ShiftRepository shifts, EmployeeRepository employees, BranchRepository branches,
                        @Value("${oms.rules.inter-branch-margin-minutes}") int margin) {
        this.shifts = shifts;
        this.employees = employees;
        this.branches = branches;
        this.margin = margin;
    }

    public record ShiftCmd(Long employeeId, Long branchId, List<DayOfWeek> daysOfWeek, LocalTime startTime, LocalTime endTime) {}
    public record ShiftRow(long id, long employeeId, String employeeName, String employeeType, long branchId, String branchName,
                           List<DayOfWeek> days, LocalTime startTime, LocalTime endTime) {}

    @Transactional(readOnly = true)
    public List<ShiftRow> list(Long branchId) {
        Map<Long, Employee> emp = new HashMap<>();
        employees.findByActiveTrueOrderByLastNameAsc().forEach(e -> emp.put(e.id, e));
        Map<Long, String> br = new HashMap<>();
        branches.findAllByOrderByIdAsc().forEach(b -> br.put(b.id, b.name));
        return shifts.findByActiveTrue().stream()
                .filter(s -> emp.containsKey(s.employeeId))
                .filter(s -> branchId == null || s.branchId.equals(branchId))
                .sorted(Comparator.comparing((ShiftAssignment s) -> s.startTime))
                .map(s -> new ShiftRow(s.id, s.employeeId, emp.get(s.employeeId).fullName(), emp.get(s.employeeId).employeeType,
                        s.branchId, br.getOrDefault(s.branchId, "—"), new ArrayList<>(s.days()), s.startTime, s.endTime))
                .toList();
    }

    public ShiftAssignment assign(ShiftCmd c) {
        validate(c, null);
        ShiftAssignment s = new ShiftAssignment();
        fill(s, c);
        return shifts.save(s);
    }

    public ShiftAssignment modify(long id, ShiftCmd c) {
        ShiftAssignment s = shifts.findById(id).filter(x -> x.active)
                .orElseThrow(() -> DomainException.notFound("PER-0404", "El turno laboral seleccionado no existe"));
        validate(c, id);
        fill(s, c);
        return shifts.save(s);
    }

    public void delete(long id) {
        ShiftAssignment s = shifts.findById(id).filter(x -> x.active)
                .orElseThrow(() -> DomainException.notFound("PER-0404", "El turno laboral seleccionado no existe"));
        s.active = false;
        shifts.save(s);
    }

    private void fill(ShiftAssignment s, ShiftCmd c) {
        s.employeeId = c.employeeId();
        s.branchId = c.branchId();
        s.setDays(c.daysOfWeek());
        s.startTime = c.startTime();
        s.endTime = c.endTime();
    }

    private void validate(ShiftCmd c, Long selfId) {
        if (c.employeeId() == null || c.branchId() == null || c.daysOfWeek() == null || c.daysOfWeek().isEmpty()
                || c.startTime() == null || c.endTime() == null)
            throw DomainException.badRequest("PER-0400", "Debe completar todos los campos requeridos");
        if (!c.startTime().isBefore(c.endTime()))
            throw DomainException.badRequest("PER-0400", "La hora de inicio debe ser menor que la hora de fin");
        if (employees.findById(c.employeeId()).filter(e -> e.active).isEmpty()
                || branches.findById(c.branchId()).filter(b -> b.active).isEmpty())
            throw DomainException.notFound("PER-0404", "Empleado o sede no registrados");
        var candidate = new ShiftPolicy.Slot(selfId, c.branchId(), EnumSet.copyOf(c.daysOfWeek()), c.startTime(), c.endTime());
        var existing = shifts.findByEmployeeIdAndActiveTrue(c.employeeId()).stream()
                .map(s -> new ShiftPolicy.Slot(s.id, s.branchId, s.days(), s.startTime, s.endTime)).toList();
        ShiftPolicy.findConflict(candidate, existing, margin).ifPresent(conf -> {
            boolean otherBranch = conf.branchId() != c.branchId();
            String msg = otherBranch
                    ? "Conflicto de horario: el empleado tiene turno en otra sede y se requieren " + margin + " min de traslado"
                    : (selfId == null ? "Conflicto de horario: el empleado ya tiene un turno asignado en ese rango"
                                      : "Conflicto de horario: los nuevos datos se cruzan con otro turno activo del empleado");
            throw DomainException.conflict(selfId == null ? "IGU-PER-0016-MSG-0002" : "IGU-PER-0037-MSG-0002", msg);
        });
    }
}
