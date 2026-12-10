package pe.omvital.oms.personal.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(schema = "personal", name = "branch")
public class Branch {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name;
    public String address;
    @Column(name = "hours_of_operation") public String hoursOfOperation;
    public boolean active = true;
    @Column(name = "created_at") public LocalDateTime createdAt = LocalDateTime.now();
}
