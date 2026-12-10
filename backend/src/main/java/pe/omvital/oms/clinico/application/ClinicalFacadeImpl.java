package pe.omvital.oms.clinico.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.clinico.api.ClinicalFacade;
import pe.omvital.oms.clinico.domain.Cita;
import pe.omvital.oms.clinico.domain.ClinicalRepositories.*;
import pe.omvital.oms.clinico.domain.Paciente;
import pe.omvital.oms.clinico.domain.TherapistBlock;
import pe.omvital.oms.shared.domain.Clock;

import java.time.LocalDate;
import java.util.Optional;

/** Implementación in-process del puerto clínico. Participa de la transacción del llamador (REQUIRED). */
@Service
@Transactional(propagation = Propagation.REQUIRED)
class ClinicalFacadeImpl implements ClinicalFacade {
    private final PacienteRepository pacientes;
    private final EvaluacionRepository evaluaciones;
    private final CitaRepository citas;
    private final TherapistBlockRepository blocks;

    ClinicalFacadeImpl(PacienteRepository pacientes, EvaluacionRepository evaluaciones,
                       CitaRepository citas, TherapistBlockRepository blocks) {
        this.pacientes = pacientes;
        this.evaluaciones = evaluaciones;
        this.citas = citas;
        this.blocks = blocks;
    }

    private static PatientView view(Paciente p) {
        return new PatientView(p.id, p.dni, p.fullName(), p.branchId, p.enabledForTreatment, p.hasDebtBlock);
    }

    @Override @Transactional(readOnly = true)
    public Optional<PatientView> findPatientByDni(String dni) { return pacientes.findByDni(dni).map(ClinicalFacadeImpl::view); }

    @Override @Transactional(readOnly = true)
    public Optional<PatientView> findPatient(long id) { return pacientes.findById(id).map(ClinicalFacadeImpl::view); }

    @Override @Transactional(readOnly = true)
    public boolean hasEvaluationOn(long patientId, LocalDate date) {
        return evaluaciones.existsByPacienteIdAndEvalDate(patientId, date);
    }

    @Override
    public void notifyPackagePaid(long patientId, long saleId) {
        pacientes.findById(patientId).ifPresent(p -> {
            p.enabledForTreatment = true;
            pacientes.save(p);
        });
    }

    @Override
    public void blockForDebt(long patientId) {
        pacientes.findById(patientId).ifPresent(p -> {
            if (p.hasDebtBlock) return;
            p.hasDebtBlock = true;
            pacientes.save(p);
            for (Cita c : citas.findByPacienteIdAndStartsAtAfter(patientId, Clock.now())) {
                if (Cita.PROGRAMADA.equals(c.status)) {
                    c.status = Cita.BLOQUEADA;
                    c.blockReason = "Cuota vencida: regularizar en caja";
                    citas.save(c);
                }
            }
        });
    }

    @Override
    public void unblockAppointments(long patientId) {
        pacientes.findById(patientId).ifPresent(p -> {
            p.hasDebtBlock = false;
            pacientes.save(p);
            for (Cita c : citas.findByPacienteIdAndStartsAtAfter(patientId, Clock.now())) {
                if (Cita.BLOQUEADA.equals(c.status) && c.blockReason != null && c.blockReason.startsWith("Cuota")) {
                    c.status = Cita.PROGRAMADA;
                    c.blockReason = null;
                    citas.save(c);
                }
            }
        });
    }

    @Override
    public void disableTreatment(long patientId) {
        pacientes.findById(patientId).ifPresent(p -> { p.enabledForTreatment = false; pacientes.save(p); });
    }

    @Override
    public void blockTherapistAvailability(long employeeId, LocalDate from, LocalDate to, String sourceRef, String reason) {
        releaseTherapistAvailability(sourceRef); // idempotente ante re-aprobaciones / ediciones
        TherapistBlock b = new TherapistBlock();
        b.therapistId = employeeId;
        b.startDate = from;
        b.endDate = to;
        b.sourceRef = sourceRef;
        b.reason = reason;
        blocks.save(b);
        for (Cita c : citas.findByTherapistIdAndStartsAtBetween(employeeId, from.atStartOfDay(), to.plusDays(1).atStartOfDay())) {
            if (Cita.PROGRAMADA.equals(c.status)) {
                c.status = Cita.BLOQUEADA;
                c.blockReason = "Terapeuta no disponible (" + reason + ")";
                citas.save(c);
            }
        }
    }

    @Override
    public void releaseTherapistAvailability(String sourceRef) {
        for (TherapistBlock b : blocks.findBySourceRefAndActiveTrue(sourceRef)) {
            b.active = false;
            blocks.save(b);
            for (Cita c : citas.findByTherapistIdAndStartsAtBetween(b.therapistId, b.startDate.atStartOfDay(), b.endDate.plusDays(1).atStartOfDay())) {
                if (Cita.BLOQUEADA.equals(c.status) && c.blockReason != null && c.blockReason.startsWith("Terapeuta")) {
                    c.status = Cita.PROGRAMADA;
                    c.blockReason = null;
                    citas.save(c);
                }
            }
        }
    }

    @Override
    public void deactivateTherapist(long employeeId) {
        for (Cita c : citas.findByTherapistIdAndStartsAtAfter(employeeId, Clock.now())) {
            if (Cita.PROGRAMADA.equals(c.status)) {
                c.status = Cita.BLOQUEADA;
                c.blockReason = "Terapeuta dado de baja: reprogramar";
                citas.save(c);
            }
        }
    }
}
