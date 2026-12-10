package pe.omvital.oms.personal.domain;

import jakarta.persistence.*;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.*;

@Entity
@Table(schema = "personal", name = "shift_assignment")
public class ShiftAssignment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "employee_id") public Long employeeId;
    @Column(name = "branch_id") public Long branchId;
    @Column(name = "days_of_week") public String daysOfWeek;
    @Column(name = "start_time") public LocalTime startTime;
    @Column(name = "end_time") public LocalTime endTime;
    public boolean active = true;

    public Set<DayOfWeek> days() {
        Set<DayOfWeek> s = EnumSet.noneOf(DayOfWeek.class);
        if (daysOfWeek == null || daysOfWeek.isBlank()) return s;
        for (String d : daysOfWeek.split(",")) s.add(DayOfWeek.valueOf(d.trim()));
        return s;
    }

    public void setDays(Collection<DayOfWeek> days) {
        daysOfWeek = String.join(",", new TreeSet<>(days).stream().map(Enum::name).toList());
    }
}
