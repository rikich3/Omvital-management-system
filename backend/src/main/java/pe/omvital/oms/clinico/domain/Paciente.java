package pe.omvital.oms.clinico.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(schema = "clinico", name = "paciente")
public class Paciente {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String dni;
    @Column(name = "first_name") public String firstName;
    @Column(name = "last_name") public String lastName;
    public String phone;
    @Column(name = "birth_date") public LocalDate birthDate;
    public String diagnosis;
    @Column(name = "branch_id") public Long branchId;
    @Column(name = "enabled_for_treatment") public boolean enabledForTreatment;
    @Column(name = "has_debt_block") public boolean hasDebtBlock;
    @Column(name = "created_at") public LocalDateTime createdAt = LocalDateTime.now();

    public String fullName() { return firstName + " " + lastName; }

    /** Regla de dominio: solo se agenda tratamiento si hay paquete habilitado y sin deuda vencida. */
    public boolean canBookTreatment() { return enabledForTreatment && !hasDebtBlock; }
}
