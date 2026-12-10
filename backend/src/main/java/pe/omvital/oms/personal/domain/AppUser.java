package pe.omvital.oms.personal.domain;

import jakarta.persistence.*;

@Entity
@Table(schema = "personal", name = "app_user")
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String username;
    @Column(name = "password_hash") public String passwordHash;
    @Column(name = "display_name") public String displayName;
    @Column(name = "employee_id") public Long employeeId;
    @Column(name = "role_id") public Long roleId;
    @Column(name = "branch_id") public Long branchId;
    public boolean active = true;
}
