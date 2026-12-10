package pe.omvital.oms.clinico.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Puertos de salida de persistencia del módulo Clínico (implementados por Spring Data en infraestructura). */
public final class ClinicalRepositories {
    private ClinicalRepositories() {}

    public interface PacienteRepository {
        Paciente save(Paciente p);
        Optional<Paciente> findById(Long id);
        Optional<Paciente> findByDni(String dni);
        boolean existsByDni(String dni);
        List<Paciente> search(Long branchId, String q);
    }

    public interface EvaluacionRepository {
        Evaluacion save(Evaluacion e);
        boolean existsByPacienteIdAndEvalDate(Long pacienteId, LocalDate date);
        List<Evaluacion> findByPacienteIdOrderByEvalDateDesc(Long pacienteId);
    }

    public interface CitaRepository {
        Cita save(Cita c);
        Optional<Cita> findById(Long id);
        List<Cita> findAgenda(Long branchId, LocalDateTime from, LocalDateTime to);
        List<Cita> findByTherapistIdAndStartsAtBetween(Long therapistId, LocalDateTime from, LocalDateTime to);
        List<Cita> findByPacienteIdAndStartsAtAfter(Long pacienteId, LocalDateTime after);
        List<Cita> findByPacienteIdOrderByStartsAtDesc(Long pacienteId);
        List<Cita> findByTherapistIdAndStartsAtAfter(Long therapistId, LocalDateTime after);
    }

    public interface SesionRepository {
        SesionTratamiento save(SesionTratamiento s);
        List<SesionTratamiento> findByPacienteIdOrderBySessionDateDesc(Long pacienteId);
    }

    public interface TherapistBlockRepository {
        TherapistBlock save(TherapistBlock b);
        List<TherapistBlock> findBySourceRefAndActiveTrue(String sourceRef);
        List<TherapistBlock> findByTherapistIdAndActiveTrue(Long therapistId);
        List<TherapistBlock> findActiveBetween(LocalDate from, LocalDate to);
    }
}
