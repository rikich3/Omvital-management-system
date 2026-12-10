package pe.omvital.oms.personal.domain;

import jakarta.persistence.*;

@Entity
@Table(schema = "personal", name = "biometric_device")
public class BiometricDevice {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String code;
    @Column(name = "branch_id") public Long branchId;
    @Column(name = "api_key") public String apiKey;
    public boolean active = true;
}
