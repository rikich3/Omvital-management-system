package pe.omvital.oms.personal.domain;

import jakarta.persistence.*;
import java.util.*;

@Entity
@Table(schema = "personal", name = "role")
public class Role {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name;
    @Column(name = "permissions") public String permissionsCsv = "";
    @Column(name = "all_branches") public boolean allBranches;
    @Column(name = "system_role") public boolean systemRole;
    public boolean active = true;

    public Set<String> permissions() {
        if (permissionsCsv == null || permissionsCsv.isBlank()) return new TreeSet<>();
        return new TreeSet<>(Arrays.asList(permissionsCsv.split(",")));
    }

    public void setPermissions(Collection<String> perms) { permissionsCsv = String.join(",", new TreeSet<>(perms)); }
}
