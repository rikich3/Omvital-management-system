package pe.omvital.oms.pagos.infrastructure;

import org.springframework.stereotype.Component;
import pe.omvital.oms.clinico.api.ClinicalFacade;
import pe.omvital.oms.pagos.domain.PaymentsPorts.ClinicalPort;
import pe.omvital.oms.shared.domain.Clock;

import java.util.Optional;

/** InProcessClinicalAdp: consulta DNI/evaluación y habilita/bloquea citas, dentro de la misma transacción. */
@Component
class InProcessClinicalAdapter implements ClinicalPort {
    private final ClinicalFacade clinical;

    InProcessClinicalAdapter(ClinicalFacade clinical) { this.clinical = clinical; }

    private static Patient map(ClinicalFacade.PatientView v) {
        return new Patient(v.id(), v.dni(), v.fullName(), v.branchId(), v.enabledForTreatment(), v.debtBlock());
    }

    @Override public Optional<Patient> findByDni(String dni) { return clinical.findPatientByDni(dni).map(InProcessClinicalAdapter::map); }
    @Override public Optional<Patient> findById(long id) { return clinical.findPatient(id).map(InProcessClinicalAdapter::map); }
    @Override public boolean hasEvaluationToday(long patientId) { return clinical.hasEvaluationOn(patientId, Clock.today()); }
    @Override public void notifyPackagePaid(long patientId, long saleId) { clinical.notifyPackagePaid(patientId, saleId); }
    @Override public void blockForDebt(long patientId) { clinical.blockForDebt(patientId); }
    @Override public void unblockAppointments(long patientId) { clinical.unblockAppointments(patientId); }
    @Override public void disableTreatment(long patientId) { clinical.disableTreatment(patientId); }
}
