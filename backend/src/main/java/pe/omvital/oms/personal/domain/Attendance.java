package pe.omvital.oms.personal.domain;

import jakarta.persistence.*;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(schema = "personal", name = "attendance")
public class Attendance {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "employee_id") public Long employeeId;
    @Column(name = "branch_id") public Long branchId;
    @Column(name = "work_date") public LocalDate workDate;
    @Column(name = "clock_in") public LocalDateTime clockIn;
    @Column(name = "clock_out") public LocalDateTime clockOut;
    @Column(name = "tardiness_minutes") public int tardinessMinutes;
    @Column(name = "is_absent") public boolean absent;
    @Column(name = "registration_method") public String registrationMethod;
    public String justification;
    @Column(name = "compensation_minutes") public int compensationMinutes;

    public int workedMinutes() {
        if (clockIn == null || clockOut == null) return 0;
        return (int) Duration.between(clockIn, clockOut).toMinutes();
    }
}
