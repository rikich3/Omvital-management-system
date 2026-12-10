package pe.omvital.oms.pagos.domain;

import jakarta.persistence.*;

/** Referencia local del paciente clínico (pagos.patient → clinico.paciente). */
@Entity
@Table(schema = "pagos", name = "patient")
public class PatientRef {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "external_patient_id") public Long externalPatientId;
    @Column(name = "id_number") public String idNumber;
    @Column(name = "full_name") public String fullName;
    public String status = "ACTIVE";
}
