package pe.omvital.oms.personal.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Bolsa de horas de practicantes: minutos adeudados por tardanzas, compensables los sábados. */
@Entity
@Table(schema = "personal", name = "hour_bank")
public class HourBank {
    @Id @Column(name = "employee_id") public Long employeeId;
    @Column(name = "balance_minutes") public int balanceMinutes;
    @Column(name = "updated_at") public LocalDateTime updatedAt = LocalDateTime.now();
}
