package pe.omvital.oms.clinico.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.clinico.domain.*;
import pe.omvital.oms.clinico.domain.ClinicalRepositories.*;
import pe.omvital.oms.personal.api.PersonalDirectory;
import pe.omvital.oms.shared.domain.Clock;
import pe.omvital.oms.shared.domain.DomainException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** Casos de uso del módulo Clínico: pacientes, evaluaciones, agenda y evolución. */
@Service
@Transactional
public class ClinicalService {
    private final PacienteRepository pacientes;
    private final EvaluacionRepository evaluaciones;
    private final CitaRepository citas;
    private final SesionRepository sesiones;
    private final TherapistBlockRepository blocks;
    private final PersonalDirectory personal;

    public ClinicalService(PacienteRepository pacientes, EvaluacionRepository evaluaciones, CitaRepository citas,
                           SesionRepository sesiones, TherapistBlockRepository blocks, PersonalDirectory personal) {
        this.pacientes = pacientes;
        this.evaluaciones = evaluaciones;
        this.citas = citas;
        this.sesiones = sesiones;
        this.blocks = blocks;
        this.personal = personal;
    }

    // ---------- Pacientes ----------
    public record PatientCmd(String dni, String firstName, String lastName, String phone, LocalDate birthDate, String diagnosis) {}

    public Paciente createPatient(PatientCmd c, long sedeId) {
        validateDni(c.dni());
        if (blank(c.firstName()) || blank(c.lastName())) throw DomainException.badRequest("CLI-0001", "Nombres y apellidos son obligatorios");
        if (pacientes.existsByDni(c.dni())) throw DomainException.conflict("CLI-0002", "Ya existe un paciente con ese DNI");
        Paciente p = new Paciente();
        p.dni = c.dni();
        apply(p, c);
        p.branchId = sedeId;
        return pacientes.save(p);
    }

    public Paciente updatePatient(long id, PatientCmd c) {
        Paciente p = pacientes.findById(id).orElseThrow(() -> DomainException.notFound("CLI-0003", "Paciente no encontrado"));
        apply(p, c);
        return pacientes.save(p);
    }

    private static void apply(Paciente p, PatientCmd c) {
        p.firstName = c.firstName().trim();
        p.lastName = c.lastName().trim();
        p.phone = c.phone();
        p.birthDate = c.birthDate();
        p.diagnosis = c.diagnosis();
    }

    @Transactional(readOnly = true)
    public List<Paciente> searchPatients(Long sedeId, String q) {
        return pacientes.search(sedeId, blank(q) ? null : q.trim());
    }

    public record PatientFile(Paciente patient, List<Evaluacion> evaluations, List<SesionTratamiento> sessions, List<AgendaItem> appointments) {}

    @Transactional(readOnly = true)
    public PatientFile patientFile(long id) {
        Paciente p = pacientes.findById(id).orElseThrow(() -> DomainException.notFound("CLI-0003", "Paciente no encontrado"));
        List<AgendaItem> appts = citas.findByPacienteIdOrderByStartsAtDesc(id).stream().map(this::toItem).toList();
        return new PatientFile(p, evaluaciones.findByPacienteIdOrderByEvalDateDesc(id),
                sesiones.findByPacienteIdOrderBySessionDateDesc(id), appts);
    }

    // ---------- Evaluaciones ----------
    public Evaluacion registerEvaluation(long patientId, Long therapistId, String notes, long sedeId) {
        Paciente p = pacientes.findById(patientId).orElseThrow(() -> DomainException.notFound("CLI-0003", "Paciente no encontrado"));
        Evaluacion e = new Evaluacion();
        e.pacienteId = p.id;
        e.branchId = sedeId;
        e.therapistId = therapistId;
        e.evalDate = Clock.today();
        e.notes = notes;
        return evaluaciones.save(e);
    }

    // ---------- Agenda ----------
    public record AgendaItem(long id, long patientId, String patientName, String patientDni, Long therapistId,
                             String therapistName, long branchId, LocalDateTime startsAt, int durationMin,
                             String status, String blockReason, String notes) {}

    public record BookCmd(long patientId, Long therapistId, LocalDateTime startsAt, Integer durationMin, String notes) {}

    public AgendaItem book(BookCmd cmd, long sedeId) {
        Paciente p = pacientes.findById(cmd.patientId()).orElseThrow(() -> DomainException.notFound("CLI-0003", "Paciente no encontrado"));
        if (!p.enabledForTreatment)
            throw DomainException.conflict("CLI-0010", "El paciente aún no tiene un paquete habilitado. Primero debe pasar por caja.");
        if (p.hasDebtBlock)
            throw DomainException.conflict("CLI-0011", "El paciente tiene una cuota vencida. Debe regularizar en caja antes de agendar.");
        if (cmd.startsAt() == null) throw DomainException.badRequest("CLI-0012", "Indica fecha y hora de la cita");
        int dur = cmd.durationMin() == null ? 45 : cmd.durationMin();
        if (cmd.therapistId() != null) {
            LocalDate d = cmd.startsAt().toLocalDate();
            boolean blocked = blocks.findByTherapistIdAndActiveTrue(cmd.therapistId()).stream().anyMatch(b -> b.covers(d));
            if (blocked) throw DomainException.conflict("CLI-0013", "El terapeuta no está disponible ese día (permiso, falta o vacaciones)");
            boolean clash = citas.findByTherapistIdAndStartsAtBetween(cmd.therapistId(), d.atStartOfDay(), d.plusDays(1).atStartOfDay())
                    .stream().filter(c -> !Cita.CANCELADA.equals(c.status)).anyMatch(c -> c.overlaps(cmd.startsAt(), dur));
            if (clash) throw DomainException.conflict("CLI-0014", "El terapeuta ya tiene una cita en ese horario");
        }
        Cita c = new Cita();
        c.pacienteId = p.id;
        c.branchId = sedeId;
        c.therapistId = cmd.therapistId();
        c.startsAt = cmd.startsAt();
        c.durationMin = dur;
        c.notes = cmd.notes();
        return toItem(citas.save(c));
    }

    public AgendaItem changeStatus(long citaId, String status) {
        Cita c = citas.findById(citaId).orElseThrow(() -> DomainException.notFound("CLI-0015", "Cita no encontrada"));
        if (!Set.of(Cita.ATENDIDA, Cita.CANCELADA, Cita.PROGRAMADA).contains(status))
            throw DomainException.badRequest("CLI-0016", "Estado de cita inválido");
        if (Cita.BLOQUEADA.equals(c.status) && Cita.ATENDIDA.equals(status))
            throw DomainException.conflict("CLI-0017", "La cita está bloqueada: " + c.blockReason);
        c.status = status;
        return toItem(citas.save(c));
    }

    @Transactional(readOnly = true)
    public List<AgendaItem> agenda(Long sedeId, LocalDate from, LocalDate to) {
        return citas.findAgenda(sedeId, from.atStartOfDay(), to.plusDays(1).atStartOfDay()).stream().map(this::toItem).toList();
    }

    @Transactional(readOnly = true)
    public List<TherapistBlock> blocksBetween(LocalDate from, LocalDate to) { return blocks.findActiveBetween(from, to); }

    // ---------- Evolución ----------
    public SesionTratamiento registerSession(long patientId, Long citaId, Long therapistId, Integer painLevel, String evolution) {
        pacientes.findById(patientId).orElseThrow(() -> DomainException.notFound("CLI-0003", "Paciente no encontrado"));
        if (painLevel != null && (painLevel < 0 || painLevel > 10)) throw DomainException.badRequest("CLI-0018", "La escala de dolor (EVA) va de 0 a 10");
        if (blank(evolution)) throw DomainException.badRequest("CLI-0019", "Describe brevemente la evolución del paciente");
        SesionTratamiento s = new SesionTratamiento();
        s.pacienteId = patientId;
        s.citaId = citaId;
        s.therapistId = therapistId;
        s.sessionDate = Clock.today();
        s.painLevel = painLevel;
        s.evolution = evolution;
        if (citaId != null) citas.findById(citaId).ifPresent(c -> { c.status = Cita.ATENDIDA; citas.save(c); });
        return sesiones.save(s);
    }

    private AgendaItem toItem(Cita c) {
        Paciente p = pacientes.findById(c.pacienteId).orElseThrow();
        String therapist = c.therapistId == null ? null : personal.employee(c.therapistId).map(PersonalDirectory.EmployeeView::fullName).orElse("—");
        return new AgendaItem(c.id, p.id, p.fullName(), p.dni, c.therapistId, therapist, c.branchId, c.startsAt,
                c.durationMin, c.status, c.blockReason, c.notes);
    }

    static void validateDni(String dni) {
        if (dni == null || !dni.matches("\\d{8}")) throw DomainException.badRequest("CLI-0004", "El DNI debe tener 8 dígitos");
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }
}
