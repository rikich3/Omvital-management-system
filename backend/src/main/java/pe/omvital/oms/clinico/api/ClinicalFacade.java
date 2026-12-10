package pe.omvital.oms.clinico.api;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Puerto de aplicación PÚBLICO del módulo Clínico. Es la única puerta de entrada para
 * los demás módulos (Pagos, Personal): llamadas directas in-process dentro de la misma
 * transacción (ADR-0004). ArchUnit impide acceder a sus clases internas.
 */
public interface ClinicalFacade {

    record PatientView(long id, String dni, String fullName, long branchId,
                       boolean enabledForTreatment, boolean debtBlock) {}

    Optional<PatientView> findPatientByDni(String dni);

    Optional<PatientView> findPatient(long patientId);

    /** ¿El paciente pasó evaluación hoy? (habilita el descuento de S/ 25). */
    boolean hasEvaluationOn(long patientId, LocalDate date);

    /** Paquete pagado (abono inicial registrado): habilita al paciente para su tratamiento. */
    void notifyPackagePaid(long patientId, long saleId);

    /** Deuda vencida: bloquea las citas futuras del paciente. */
    void blockForDebt(long patientId);

    /** Deuda regularizada: libera las citas bloqueadas por deuda. */
    void unblockAppointments(long patientId);

    /** Sin paquetes vigentes (p.ej. venta anulada): deshabilita al paciente. */
    void disableTreatment(long patientId);

    /** Incidencia aprobada en Personal: bloquea la agenda del terapeuta en el acto. */
    void blockTherapistAvailability(long employeeId, LocalDate from, LocalDate to, String sourceRef, String reason);

    /** Incidencia eliminada o rechazada: restaura la disponibilidad. */
    void releaseTherapistAvailability(String sourceRef);

    /** Baja de empleado: sus citas futuras pasan a reprogramación. */
    void deactivateTherapist(long employeeId);
}
