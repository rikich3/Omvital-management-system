package pe.omvital.oms.personal.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.clinico.api.ClinicalFacade;
import pe.omvital.oms.personal.domain.*;
import pe.omvital.oms.personal.domain.PersonalRepositories.*;
import pe.omvital.oms.shared.domain.Clock;
import pe.omvital.oms.shared.domain.DomainException;
import pe.omvital.oms.shared.events.DomainEventPublisher;
import pe.omvital.oms.shared.events.OmsEvents;

import java.time.LocalDate;
import java.util.*;

/**
 * Incidencias laborales (EDU-0019): permisos, faltas y vacaciones. La aprobación bloquea
 * en el acto la agenda clínica del terapeuta mediante llamada in-process (ADR-0004).
 */
@Service
@Transactional
public class ExceptionService {
    private final ExceptionRepository exceptions;
    private final EmployeeRepository employees;
    private final ClinicalFacade clinical;
    private final DomainEventPublisher events;

    public ExceptionService(ExceptionRepository exceptions, EmployeeRepository employees, ClinicalFacade clinical, DomainEventPublisher events) {
        this.exceptions = exceptions;
        this.employees = employees;
        this.clinical = clinical;
        this.events = events;
    }

    public record ExceptionCmd(Long employeeId, String reason, LocalDate startDate, LocalDate endDate,
                               Integer committedHours, String observations, String approvalStatus) {}

    public record ExceptionRow(long id, String kind, long employeeId, String employeeName, String employeeType, String reason,
                               LocalDate startDate, LocalDate endDate, Integer committedHours, String observations,
                               String approvalStatus, String effectiveStatus, long days) {}

    @Transactional(readOnly = true)
    public List<ExceptionRow> list(String kind) {
        LocalDate today = Clock.today();
        return exceptions.findByKindAndActiveTrueOrderByStartDateDesc(kind).stream().map(x -> row(x, today)).toList();
    }

    private ExceptionRow row(WorkException x, LocalDate today) {
        Employee e = employees.findById(x.employeeId).orElseThrow();
        long days = x.endDate.toEpochDay() - x.startDate.toEpochDay() + 1;
        return new ExceptionRow(x.id, x.kind, e.id, e.fullName(), e.employeeType, x.reason, x.startDate, x.endDate,
                x.committedHours, x.observations, x.approvalStatus, x.effectiveStatus(today), days);
    }

    public ExceptionRow create(String kind, ExceptionCmd c) {
        Employee e = activeEmployee(c.employeeId(), kind);
        LocalDate start = c.startDate();
        LocalDate end = WorkException.FALTA.equals(kind) ? start : c.endDate();
        if (start == null || end == null) throw DomainException.badRequest("PER-0400", "Indica las fechas de la incidencia");
        if (start.isAfter(end)) throw DomainException.badRequest(msg(kind, "0003"), "La fecha de inicio no puede ser posterior a la fecha de fin");
        if (c.reason() == null || c.reason().isBlank()) throw DomainException.badRequest("PER-0400", "Indica el motivo");
        if (WorkException.FALTA.equals(kind) && exceptions.existsAbsence(e.id, start))
            throw DomainException.conflict("IGU-PER-0019-MSG-0003", "Ya existe una falta registrada para el período seleccionado");

        WorkException x = new WorkException();
        x.employeeId = e.id;
        x.kind = kind;
        x.reason = c.reason().trim();
        x.startDate = start;
        x.endDate = end;
        x.committedHours = c.committedHours();
        x.observations = c.observations();
        // Permiso: nace PENDIENTE (ESP-PER-0007). Falta: es un hecho, se registra APROBADA. Vacaciones: según selector.
        x.approvalStatus = switch (kind) {
            case WorkException.FALTA -> WorkException.APROBADO;
            case WorkException.VACACIONES -> normalizeStatus(c.approvalStatus());
            default -> WorkException.PENDIENTE;
        };
        x = exceptions.save(x);
        if (WorkException.APROBADO.equals(x.approvalStatus)) block(x, e);
        return row(x, Clock.today());
    }

    public ExceptionRow update(long id, ExceptionCmd c) {
        WorkException x = find(id);
        LocalDate today = Clock.today();
        if (WorkException.FINALIZADO.equals(x.effectiveStatus(today)))
            throw DomainException.conflict("IGU-PER-0009-MSG-0002", "El registro seleccionado ya finalizó y no puede ser modificado");
        if (WorkException.VACACIONES.equals(x.kind) && !today.isBefore(x.startDate))
            throw DomainException.conflict("IGU-PER-0031-MSG-0002", "El período vacacional ya inició y no puede modificarse.");
        LocalDate start = c.startDate() != null ? c.startDate() : x.startDate;
        LocalDate end = WorkException.FALTA.equals(x.kind) ? start : (c.endDate() != null ? c.endDate() : x.endDate);
        if (start.isAfter(end)) throw DomainException.badRequest(msg(x.kind, "0003"), "La fecha de inicio no puede ser posterior a la fecha de fin");
        if (c.reason() == null || c.reason().isBlank() || (c.committedHours() != null && c.committedHours() < 0))
            throw DomainException.badRequest("IGU-PER-0021-MSG-0002", "Los datos ingresados no son válidos");
        x.reason = c.reason().trim();
        x.startDate = start;
        x.endDate = end;
        x.committedHours = c.committedHours();
        x.observations = c.observations();
        if (WorkException.VACACIONES.equals(x.kind) && c.approvalStatus() != null) x.approvalStatus = normalizeStatus(c.approvalStatus());
        x = exceptions.save(x);
        Employee e = employees.findById(x.employeeId).orElseThrow();
        if (WorkException.APROBADO.equals(x.approvalStatus)) block(x, e);
        else clinical.releaseTherapistAvailability(x.sourceRef());
        return row(x, today);
    }

    /** PATCH /exceptions/{id}/approve — Secuencia esencial de Personal, flujo 2. */
    public ExceptionRow decide(long id, boolean approve) {
        WorkException x = find(id);
        if (WorkException.FALTA.equals(x.kind)) throw DomainException.conflict("PER-0422", "Las faltas no requieren aprobación");
        x.approvalStatus = approve ? WorkException.APROBADO : WorkException.RECHAZADO;
        x = exceptions.save(x);
        Employee e = employees.findById(x.employeeId).orElseThrow();
        if (approve) {
            block(x, e);
            events.publish(new OmsEvents.ExceptionApproved(x.id, e.id, e.fullName(), x.kind, x.startDate + " → " + x.endDate, Clock.now()));
        } else {
            clinical.releaseTherapistAvailability(x.sourceRef());
        }
        return row(x, Clock.today());
    }

    public void delete(long id) {
        WorkException x = find(id);
        x.active = false;
        exceptions.save(x);
        if (WorkException.APROBADO.equals(x.approvalStatus)) clinical.releaseTherapistAvailability(x.sourceRef());
    }

    private void block(WorkException x, Employee e) {
        String label = switch (x.kind) { case WorkException.FALTA -> "falta"; case WorkException.VACACIONES -> "vacaciones"; default -> "permiso"; };
        clinical.blockTherapistAvailability(e.id, x.startDate, x.endDate, x.sourceRef(), label);
    }

    private WorkException find(long id) {
        return exceptions.findById(id).filter(w -> w.active)
                .orElseThrow(() -> DomainException.notFound("PER-0404", "El registro seleccionado no existe o fue eliminado"));
    }

    private Employee activeEmployee(Long id, String kind) {
        if (id == null) throw DomainException.badRequest("PER-0400", "Selecciona un empleado");
        return employees.findById(id).filter(e -> e.active)
                .orElseThrow(() -> DomainException.notFound(msg(kind, "0002"), "El empleado seleccionado no existe o se encuentra inactivo"));
    }

    private static String normalizeStatus(String s) {
        if (s == null) return WorkException.PENDIENTE;
        return switch (s.toUpperCase()) {
            case "APROBADO" -> WorkException.APROBADO;
            case "RECHAZADO" -> WorkException.RECHAZADO;
            default -> WorkException.PENDIENTE;
        };
    }

    private static String msg(String kind, String n) {
        String igu = switch (kind) { case WorkException.FALTA -> "0019"; case WorkException.VACACIONES -> "0030"; default -> "0007"; };
        return "IGU-PER-" + igu + "-MSG-" + n;
    }
}
