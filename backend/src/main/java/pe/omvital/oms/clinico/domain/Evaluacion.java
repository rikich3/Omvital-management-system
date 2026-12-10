package pe.omvital.oms.clinico.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(schema = "clinico", name = "cita_evaluacion")
public class Evaluacion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "paciente_id") public Long pacienteId;
    @Column(name = "branch_id") public Long branchId;
    @Column(name = "therapist_id") public Long therapistId;
    @Column(name = "eval_date") public LocalDate evalDate;
    public String notes;
    @Column(name = "created_at") public LocalDateTime createdAt = LocalDateTime.now();
}
