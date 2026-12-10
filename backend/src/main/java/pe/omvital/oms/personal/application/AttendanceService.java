package pe.omvital.oms.personal.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.personal.domain.*;
import pe.omvital.oms.personal.domain.PersonalRepositories.*;
import pe.omvital.oms.shared.domain.Clock;
import pe.omvital.oms.shared.domain.DomainException;
import pe.omvital.oms.shared.events.DomainEventPublisher;
import pe.omvital.oms.shared.events.OmsEvents;

import java.time.*;
import java.util.*;

/**
 * Asistencia (EDU-0003) con contingencia offline (RNF-0012). ESP-PER-0005, 0011, 0012 y 0013.
 * Toda marca cruda se registra con clave natural (employee_id, marked_at, branch_id): reenviar
 * un lote tras un corte de internet es idempotente.
 */
@Service
@Transactional
public class AttendanceService {
    public enum MarkOutcome { CLOCK_IN, CLOCK_OUT, DUPLICATE, ALREADY_CLOSED, UNKNOWN_EMPLOYEE }

    private final AttendanceRepository attendance;
    private final AttendanceMarkRepository marks;
    private final EmployeeRepository employees;
    private final BranchRepository branches;
    private final ShiftRepository shifts;
    private final HourBankRepository hourBank;
    private final DeviceRepository devices;
    private final ExceptionRepository exceptions;
    private final DomainEventPublisher events;
    private final int tolerance;

    public AttendanceService(AttendanceRepository attendance, AttendanceMarkRepository marks, EmployeeRepository employees,
                             BranchRepository branches, ShiftRepository shifts, HourBankRepository hourBank,
                             DeviceRepository devices, ExceptionRepository exceptions, DomainEventPublisher events,
                             @Value("${oms.rules.tardiness-tolerance-minutes}") int tolerance) {
        this.attendance = attendance;
        this.marks = marks;
        this.employees = employees;
        this.branches = branches;
        this.shifts = shifts;
        this.hourBank = hourBank;
        this.devices = devices;
        this.exceptions = exceptions;
        this.events = events;
        this.tolerance = tolerance;
    }

    // ------------------------------------------------------------------ Marcación
    /** BiometricTokenGuard: autentica el reloj ZKTeco de la sede por su API key. */
    public BiometricDevice authenticateDevice(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) throw new DomainException(401, "DVC-0401", "Dispositivo no autenticado");
        return devices.findByApiKeyAndActiveTrue(apiKey).orElseThrow(() -> new DomainException(401, "DVC-0401", "Dispositivo no autenticado"));
    }

    public record MarkResult(MarkOutcome outcome, String employeeName, LocalDateTime at, int tardinessMinutes) {}

    public MarkResult registerMark(long employeeId, long branchId, LocalDateTime markedAt, String source) {
        Optional<Employee> emp = employees.findById(employeeId).filter(e -> e.active);
        if (emp.isEmpty()) return new MarkResult(MarkOutcome.UNKNOWN_EMPLOYEE, null, markedAt, 0);
        LocalDateTime at = markedAt.withNano(0);
        if (marks.existsByEmployeeIdAndMarkedAtAndBranchId(employeeId, at, branchId))
            return new MarkResult(MarkOutcome.DUPLICATE, emp.get().fullName(), at, 0);

        AttendanceMark m = new AttendanceMark();
        m.employeeId = employeeId;
        m.branchId = branchId;
        m.markedAt = at;
        m.source = source;
        marks.save(m);

        Employee e = emp.get();
        LocalDate day = at.toLocalDate();
        Optional<Attendance> today = attendance.findByEmployeeIdAndWorkDate(employeeId, day);
        if (today.isEmpty()) {
            Attendance a = new Attendance();
            a.employeeId = employeeId;
            a.branchId = branchId;
            a.workDate = day;
            a.clockIn = at;
            a.registrationMethod = source;
            a.tardinessMinutes = expectedStart(employeeId, branchId, day)
                    .map(start -> TardinessPolicy.tardinessMinutes(start, at.toLocalTime(), tolerance)).orElse(0);
            attendance.save(a);
            if (a.tardinessMinutes > 0) {
                if (e.isIntern()) addToHourBank(employeeId, a.tardinessMinutes);
                events.publish(new OmsEvents.TardinessDetected(employeeId, e.fullName(), branchId, a.tardinessMinutes, e.isIntern(), at));
            }
            return new MarkResult(MarkOutcome.CLOCK_IN, e.fullName(), at, a.tardinessMinutes);
        }
        Attendance a = today.get();
        if (a.clockOut == null && at.isAfter(a.clockIn)) {
            a.clockOut = at;
            attendance.save(a);
            return new MarkResult(MarkOutcome.CLOCK_OUT, e.fullName(), at, a.tardinessMinutes);
        }
        return new MarkResult(MarkOutcome.ALREADY_CLOSED, e.fullName(), at, a.tardinessMinutes);
    }

    public record BatchResult(int received, int accepted, int duplicates, int rejected) {}

    /** Lote offline: se ordena cronológicamente y se procesa marca por marca (idempotente). */
    public BatchResult syncBatch(long branchId, List<BatchMark> batch) {
        if (batch == null) batch = List.of();
        List<BatchMark> sorted = batch.stream().filter(b -> b.employeeId() != null && b.markedAt() != null)
                .sorted(Comparator.comparing(BatchMark::markedAt)).toList();
        int ok = 0, dup = 0, rej = batch.size() - sorted.size();
        for (BatchMark b : sorted) {
            switch (registerMark(b.employeeId(), branchId, b.markedAt(), "LOTE_OFFLINE").outcome()) {
                case CLOCK_IN, CLOCK_OUT -> ok++;
                case DUPLICATE -> dup++;
                default -> rej++;
            }
        }
        return new BatchResult(batch.size(), ok, dup, rej);
    }

    public record BatchMark(Long employeeId, LocalDateTime markedAt) {}

    private Optional<LocalTime> expectedStart(long employeeId, long branchId, LocalDate day) {
        DayOfWeek dow = day.getDayOfWeek();
        List<ShiftAssignment> todays = shifts.findByEmployeeIdAndActiveTrue(employeeId).stream()
                .filter(s -> s.days().contains(dow)).sorted(Comparator.comparing((ShiftAssignment s) -> s.startTime)).toList();
        return todays.stream().filter(s -> s.branchId == branchId).findFirst()
                .or(() -> todays.stream().findFirst()).map(s -> s.startTime);
    }

    private void addToHourBank(long employeeId, int minutes) {
        HourBank hb = hourBank.findById(employeeId).orElseGet(() -> { HourBank h = new HourBank(); h.employeeId = employeeId; return h; });
        hb.balanceMinutes += minutes;
        hb.updatedAt = Clock.now();
        hourBank.save(hb);
    }

    // ------------------------------------------------------------------ Consulta (ESP-PER-0011)
    public record AttendanceRow(long id, long employeeId, String employeeName, String employeeType, long branchId, String branchName,
                                LocalDate workDate, LocalDateTime clockIn, LocalDateTime clockOut, int workedMinutes,
                                int tardinessMinutes, String registrationMethod, String justification, int compensationMinutes,
                                Integer hourBankBalance) {}

    @Transactional(readOnly = true)
    public List<AttendanceRow> history(Long employeeId, Long branchId, LocalDate from, LocalDate to) {
        if (from == null || to == null) throw DomainException.badRequest("PER-0400", "Debe ingresar un rango de fechas válido");
        if (from.isAfter(to)) throw DomainException.badRequest("PER-0400", "La fecha de inicio no puede ser mayor que la fecha de fin");
        return attendance.history(employeeId, branchId, from, to).stream().map(this::row).toList();
    }

    private AttendanceRow row(Attendance a) {
        Employee e = employees.findById(a.employeeId).orElseThrow();
        String branch = branches.findById(a.branchId).map(b -> b.name).orElse("—");
        Integer balance = e.isIntern() ? hourBank.findById(e.id).map(h -> h.balanceMinutes).orElse(0) : null;
        return new AttendanceRow(a.id, e.id, e.fullName(), e.employeeType, a.branchId, branch, a.workDate, a.clockIn, a.clockOut,
                a.workedMinutes(), a.tardinessMinutes, a.registrationMethod, a.justification, a.compensationMinutes, balance);
    }

    // ------------------------------------------------------------------ Modificación (ESP-PER-0012)
    public record ModifyCmd(Long branchId, LocalDate workDate, LocalTime clockIn, LocalTime clockOut,
                            String registrationMethod, String justification) {}

    public AttendanceRow modify(long id, ModifyCmd c) {
        Attendance a = attendance.findById(id).orElseThrow(() -> DomainException.notFound("PER-0404", "El registro de marcación no existe"));
        if (c.branchId() == null || c.workDate() == null || c.clockIn() == null || c.clockOut() == null || c.registrationMethod() == null)
            throw DomainException.badRequest("PER-0400", "Debe completar todos los campos requeridos");
        if (!c.clockIn().isBefore(c.clockOut()))
            throw DomainException.badRequest("PER-0400", "La hora de entrada debe ser menor que la hora de salida");
        if (c.justification() == null || c.justification().trim().length() < 15)
            throw DomainException.badRequest("IGU-PER-0012-MSG-0001", "La justificación debe contener al menos 15 caracteres");
        if (branches.findById(c.branchId()).isEmpty()) throw DomainException.notFound("PER-0404", "Sede no registrada");
        a.branchId = c.branchId();
        a.workDate = c.workDate();
        a.clockIn = c.workDate().atTime(c.clockIn());
        a.clockOut = c.workDate().atTime(c.clockOut());
        a.registrationMethod = c.registrationMethod();
        a.justification = c.justification().trim();
        a.tardinessMinutes = expectedStart(a.employeeId, a.branchId, a.workDate)
                .map(start -> TardinessPolicy.tardinessMinutes(start, c.clockIn(), tolerance)).orElse(0);
        return row(attendance.save(a));
    }

    // ------------------------------------------------------------------ Bolsa de horas (ESP-PER-0013)
    public AttendanceRow compensate(long attendanceId, double hours) {
        Attendance a = attendance.findById(attendanceId)
                .orElseThrow(() -> DomainException.notFound("PER-0404", "La marcación o el empleado seleccionado no existe"));
        Employee e = employees.findById(a.employeeId).orElseThrow();
        if (!e.isIntern()) throw DomainException.badRequest("IGU-PER-0012-MSG-0003", "La compensación solo aplica para empleados practicantes");
        if (a.workDate.getDayOfWeek() != DayOfWeek.SATURDAY)
            throw DomainException.badRequest("PER-0418", "La asistencia seleccionada no corresponde a un sábado de compensación");
        if (hours <= 0) throw DomainException.badRequest("PER-0419", "Debe ingresar una cantidad válida de horas a compensar");
        int minutes = (int) Math.round(hours * 60);
        int available = a.workedMinutes() - a.compensationMinutes;
        if (minutes > available) throw DomainException.badRequest("PER-0420", "Las horas a compensar superan el tiempo laborado registrado");
        HourBank hb = hourBank.findById(e.id).orElseGet(() -> { HourBank h = new HourBank(); h.employeeId = e.id; return h; });
        if (minutes > hb.balanceMinutes) throw DomainException.badRequest("PER-0421", "Las horas a compensar superan el saldo pendiente de la bolsa de horas");
        hb.balanceMinutes -= minutes;
        hb.updatedAt = Clock.now();
        hourBank.save(hb);
        a.compensationMinutes += minutes;
        return row(attendance.save(a));
    }

    // ------------------------------------------------------------------ Tablero del día
    public record TodayRow(long employeeId, String employeeName, String employeeType, String branchName, String shift,
                           String status, LocalDateTime clockIn, LocalDateTime clockOut, int tardinessMinutes) {}

    @Transactional(readOnly = true)
    public List<TodayRow> today(Long branchId) {
        LocalDate day = Clock.today();
        DayOfWeek dow = day.getDayOfWeek();
        Map<Long, Attendance> att = new HashMap<>();
        attendance.findByWorkDate(day).forEach(a -> att.put(a.employeeId, a));
        Map<Long, WorkException> away = new HashMap<>();
        exceptions.activeOn(day).forEach(x -> away.put(x.employeeId, x));
        Map<Long, String> br = new HashMap<>();
        branches.findAllByOrderByIdAsc().forEach(b -> br.put(b.id, b.name));
        LocalTime now = Clock.now().toLocalTime();
        List<TodayRow> out = new ArrayList<>();
        for (Employee e : employees.findByActiveTrueOrderByLastNameAsc()) {
            Optional<ShiftAssignment> shift = shifts.findByEmployeeIdAndActiveTrue(e.id).stream()
                    .filter(s -> s.days().contains(dow)).filter(s -> branchId == null || s.branchId.equals(branchId))
                    .min(Comparator.comparing((ShiftAssignment s) -> s.startTime));
            Attendance a = att.get(e.id);
            if (shift.isEmpty() && a == null) continue;
            if (branchId != null && shift.isEmpty() && !a.branchId.equals(branchId)) continue;
            String status;
            if (away.containsKey(e.id)) status = away.get(e.id).kind;
            else if (a == null) status = shift.get().startTime.plusMinutes(tolerance).isBefore(now) ? "SIN_MARCA" : "POR_LLEGAR";
            else if (a.clockOut != null) status = "SALIO";
            else status = a.tardinessMinutes > 0 ? "TARDE" : "PRESENTE";
            String shiftTxt = shift.map(s -> s.startTime + "–" + s.endTime).orElse("Sin turno");
            long bid = shift.map(s -> s.branchId).orElse(a != null ? a.branchId : e.branchId);
            out.add(new TodayRow(e.id, e.fullName(), e.employeeType, br.getOrDefault(bid, "—"), shiftTxt, status,
                    a == null ? null : a.clockIn, a == null ? null : a.clockOut, a == null ? 0 : a.tardinessMinutes));
        }
        return out;
    }
}
