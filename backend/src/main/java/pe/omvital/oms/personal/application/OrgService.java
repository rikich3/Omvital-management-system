package pe.omvital.oms.personal.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.personal.domain.*;
import pe.omvital.oms.personal.domain.PersonalRepositories.*;
import pe.omvital.oms.shared.domain.DomainException;
import pe.omvital.oms.shared.security.Permission;

import java.util.*;

/** Gestión de sedes (EDU-0009) y roles (EDU-0008). ESP-PER-0001..0004 y ESP-PER-0031..0034. */
@Service
@Transactional
public class OrgService {
    private final BranchRepository branches;
    private final RoleRepository roles;
    private final AppUserRepository users;

    public OrgService(BranchRepository branches, RoleRepository roles, AppUserRepository users) {
        this.branches = branches;
        this.roles = roles;
        this.users = users;
    }

    // ---------------- Sedes ----------------
    public record BranchCmd(String name, String address, String hoursOfOperation) {}

    @Transactional(readOnly = true)
    public List<Branch> listBranches() { return branches.findAllByOrderByIdAsc(); }

    public Branch createBranch(BranchCmd c) {
        validate(c);
        if (branches.existsDuplicate(c.name().trim(), c.address().trim(), null))
            throw DomainException.conflict("IGU-PER-0005-MSG-0002", "La sede ya se encuentra registrada");
        Branch b = new Branch();
        b.name = c.name().trim();
        b.address = c.address().trim();
        b.hoursOfOperation = c.hoursOfOperation();
        return branches.save(b);
    }

    public Branch updateBranch(long id, BranchCmd c) {
        validate(c);
        Branch b = branches.findById(id).orElseThrow(() -> DomainException.notFound("PER-0404", "Sede no encontrada"));
        if (branches.existsDuplicate(c.name().trim(), c.address().trim(), id))
            throw DomainException.conflict("IGU-PER-0006-MSG-0002", "La sede ya se encuentra registrada");
        b.name = c.name().trim();
        b.address = c.address().trim();
        b.hoursOfOperation = c.hoursOfOperation();
        return branches.save(b);
    }

    public void deactivateBranch(long id) {
        Branch b = branches.findById(id).orElseThrow(() -> DomainException.notFound("PER-0404", "Sede no encontrada"));
        if (branches.findByActiveTrueOrderByIdAsc().size() <= 1)
            throw DomainException.conflict("PER-0410", "No puedes dar de baja la única sede activa");
        b.active = false;
        branches.save(b);
    }

    private static void validate(BranchCmd c) {
        if (c.name() == null || c.name().isBlank() || c.address() == null || c.address().isBlank())
            throw DomainException.badRequest("PER-0400", "Nombre y dirección de la sede son obligatorios");
    }

    // ---------------- Roles ----------------
    public record RoleCmd(String name, List<String> permissions, boolean allBranches) {}

    @Transactional(readOnly = true)
    public List<Role> listRoles() { return roles.findByActiveTrueOrderByIdAsc(); }

    public Role createRole(RoleCmd c) {
        String name = requireName(c);
        if (roles.nameTaken(name, null)) throw DomainException.conflict("IGU-PER-0001-MSG-0002", "El rol descrito ya existe!");
        Role r = new Role();
        r.name = name;
        r.setPermissions(validPerms(c.permissions()));
        r.allBranches = c.allBranches();
        return roles.save(r);
    }

    public Role updateRole(long id, RoleCmd c) {
        String name = requireName(c);
        Role r = roles.findById(id).filter(x -> x.active).orElseThrow(() -> DomainException.notFound("PER-0404", "Rol no encontrado"));
        if (roles.nameTaken(name, id)) throw DomainException.conflict("IGU-PER-0001-MSG-0002", "El nombre modificado coincide con otro rol existente");
        Set<String> perms = validPerms(c.permissions());
        if (r.systemRole && r.allBranches && !perms.contains(Permission.CONFIGURACION.name()))
            throw DomainException.conflict("PER-0411", "La Gerencia General debe conservar el permiso de configuración");
        r.name = name;
        r.setPermissions(perms);
        r.allBranches = r.systemRole && r.allBranches || c.allBranches();
        return roles.save(r);
    }

    public void deactivateRole(long id) {
        Role r = roles.findById(id).filter(x -> x.active).orElseThrow(() -> DomainException.notFound("PER-0404", "Rol no encontrado"));
        if (r.systemRole) throw DomainException.conflict("PER-0412", "Los roles base del sistema no pueden inhabilitarse");
        if (users.countByRoleIdAndActiveTrue(id) > 0)
            throw DomainException.conflict("PER-0413", "Hay usuarios activos con este rol. Reasígnalos antes de inhabilitarlo.");
        r.active = false;
        roles.save(r);
    }

    private static String requireName(RoleCmd c) {
        if (c.name() == null || c.name().isBlank()) throw DomainException.badRequest("PER-0400", "El nombre del rol es obligatorio");
        return c.name().trim();
    }

    private static Set<String> validPerms(List<String> perms) {
        Set<String> out = new TreeSet<>();
        if (perms == null) return out;
        for (String p : perms) {
            try { out.add(Permission.valueOf(p).name()); }
            catch (IllegalArgumentException e) { throw DomainException.badRequest("PER-0401", "Permiso desconocido: " + p); }
        }
        return out;
    }
}
