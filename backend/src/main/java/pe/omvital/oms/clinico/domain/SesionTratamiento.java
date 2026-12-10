package pe.omvital.oms.clinico.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(schema = "clinico", name = "tratamiento_sesion")
public class SesionTratamiento {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "paciente_id") public Long pacienteId;
    @Column(name = "cita_id") public Long citaId;
    @Column(name = "therapist_id") public Long therapistId;
    @Column(name = "session_date") public LocalDate sessionDate;
    @Column(name = "pain_level") public Integer painLevel;
    public String evolution;
    @Column(name = "created_at") public LocalDateTime createdAt = LocalDateTime.now();
}
