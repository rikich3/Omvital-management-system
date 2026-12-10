package pe.omvital.oms.personal.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(schema = "personal", name = "attendance_mark")
public class AttendanceMark {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "employee_id") public Long employeeId;
    @Column(name = "branch_id") public Long branchId;
    @Column(name = "marked_at") public LocalDateTime markedAt;
    public String source;
    @Column(name = "received_at") public LocalDateTime receivedAt = LocalDateTime.now();
}
