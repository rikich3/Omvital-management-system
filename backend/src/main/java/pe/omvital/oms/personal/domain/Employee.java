package pe.omvital.oms.personal.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(schema = "personal", name = "employee")
public class Employee {
    /** Tipos que requieren certificado de especialidad (IGU-PER-0027-ARC-0001). */
    public static final Set<String> CERTIFIED_TYPES = Set.of("FISIOTERAPEUTA", "TECNICO");
    public static final Set<String> CLINICAL_TYPES = Set.of("FISIOTERAPEUTA", "TECNICO", "PRACTICANTE", "COORDINADOR");
    public static final Set<String> TYPES = Set.of("FISIOTERAPEUTA", "TECNICO", "PRACTICANTE", "COORDINADOR", "RECEPCIONISTA", "ADMINISTRATIVO");
    public static final Set<String> CONTRACTS = Set.of("PLANILLA", "RECIBO_HONORARIOS", "PRACTICAS");

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "id_number") public String idNumber;
    @Column(name = "first_name") public String firstName;
    @Column(name = "last_name") public String lastName;
    public String phone;
    public String email;
    public String address;
    @Column(name = "contract_type") public String contractType;
    @Column(name = "employee_type") public String employeeType;
    @Column(name = "schedule_label") public String scheduleLabel;
    @Column(name = "role_id") public Long roleId;
    @Column(name = "branch_id") public Long branchId;
    @Column(name = "satisfaction_level") public Float satisfactionLevel;
    @Column(name = "certificate_file") public String certificateFile;
    public boolean active = true;
    @Column(name = "created_at") public LocalDateTime createdAt = LocalDateTime.now();

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(schema = "personal", name = "employee_specialization",
            joinColumns = @JoinColumn(name = "employee_id"), inverseJoinColumns = @JoinColumn(name = "specialization_id"))
    public Set<Specialization> specializations = new HashSet<>();

    public String fullName() { return firstName + " " + lastName; }
    public boolean isIntern() { return "PRACTICANTE".equals(employeeType); }
    public boolean requiresCertificate() { return CERTIFIED_TYPES.contains(employeeType); }
}
