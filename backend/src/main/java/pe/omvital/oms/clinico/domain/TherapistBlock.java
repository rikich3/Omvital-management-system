package pe.omvital.oms.clinico.domain;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(schema = "clinico", name = "therapist_block")
public class TherapistBlock {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "therapist_id") public Long therapistId;
    @Column(name = "source_ref") public String sourceRef;
    @Column(name = "start_date") public LocalDate startDate;
    @Column(name = "end_date") public LocalDate endDate;
    public String reason;
    public boolean active = true;

    public boolean covers(LocalDate d) { return active && !d.isBefore(startDate) && !d.isAfter(endDate); }
}
