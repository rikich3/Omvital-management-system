package pe.omvital.oms.personal.domain;

import jakarta.persistence.*;

@Entity
@Table(schema = "personal", name = "specialization")
public class Specialization {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name;
}
