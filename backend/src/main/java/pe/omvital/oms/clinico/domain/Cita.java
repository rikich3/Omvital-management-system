package pe.omvital.oms.clinico.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(schema = "clinico", name = "cita")
public class Cita {
    public static final String PROGRAMADA = "PROGRAMADA", BLOQUEADA = "BLOQUEADA", ATENDIDA = "ATENDIDA", CANCELADA = "CANCELADA";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "paciente_id") public Long pacienteId;
    @Column(name = "branch_id") public Long branchId;
    @Column(name = "therapist_id") public Long therapistId;
    @Column(name = "starts_at") public LocalDateTime startsAt;
    @Column(name = "duration_min") public int durationMin = 45;
    public String status = PROGRAMADA;
    @Column(name = "block_reason") public String blockReason;
    public String notes;

    public LocalDateTime endsAt() { return startsAt.plusMinutes(durationMin); }

    public boolean overlaps(LocalDateTime s, int minutes) {
        LocalDateTime e = s.plusMinutes(minutes);
        return startsAt.isBefore(e) && s.isBefore(endsAt());
    }
}
