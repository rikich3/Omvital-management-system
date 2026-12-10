package pe.omvital.oms.personal.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Incidencia laboral: PERMISO, FALTA o VACACIONES (tabla personal.exception). */
@Entity
@Table(schema = "personal", name = "exception")
public class WorkException {
    public static final String PERMISO = "PERMISO", FALTA = "FALTA", VACACIONES = "VACACIONES";
    public static final String PENDIENTE = "PENDIENTE", APROBADO = "APROBADO", RECHAZADO = "RECHAZADO", FINALIZADO = "FINALIZADO";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "employee_id") public Long employeeId;
    public String kind;
    public String reason;
    @Column(name = "start_date") public LocalDate startDate;
    @Column(name = "end_date") public LocalDate endDate;
    @Column(name = "committed_hours") public Integer committedHours;
    public String observations;
    @Column(name = "approval_status") public String approvalStatus = PENDIENTE;
    public boolean active = true;
    @Column(name = "created_at") public LocalDateTime createdAt = LocalDateTime.now();

    public String sourceRef() { return "EXC-" + id; }

    /** Estado efectivo: un permiso aprobado cuyo rango ya pasó se considera FINALIZADO. */
    public String effectiveStatus(LocalDate today) {
        if (APROBADO.equals(approvalStatus) && endDate.isBefore(today)) return FINALIZADO;
        return approvalStatus;
    }
}
