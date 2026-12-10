package pe.omvital.oms.personal.presentation;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import pe.omvital.oms.personal.application.OrgService;
import pe.omvital.oms.personal.application.OrgService.*;
import pe.omvital.oms.personal.domain.Branch;
import pe.omvital.oms.personal.domain.Role;
import pe.omvital.oms.shared.security.Permission;
import pe.omvital.oms.shared.web.ApiMessage;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Staff & BranchCtrl: sedes (IGU-PER-0004/0005/0006) y roles (IGU-PER-0001/0002). */
@RestController
@RequestMapping("/api/personal")
public class OrgController {
    private final OrgService org;

    public OrgController(OrgService org) { this.org = org; }

    @GetMapping("/branches")
    public List<Branch> branches() { return org.listBranches(); }

    @PostMapping("/branches")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERM_CONFIGURACION')")
    public ApiMessage createBranch(@RequestBody BranchCmd c) {
        return ApiMessage.of("IGU-PER-0005-MSG-0001", "Sede registrada correctamente", org.createBranch(c));
    }

    @PutMapping("/branches/{id}")
    @PreAuthorize("hasAuthority('PERM_CONFIGURACION')")
    public ApiMessage updateBranch(@PathVariable long id, @RequestBody BranchCmd c) {
        return ApiMessage.of("IGU-PER-0006-MSG-0001", "Sede actualizada correctamente", org.updateBranch(id, c));
    }

    @DeleteMapping("/branches/{id}")
    @PreAuthorize("hasAuthority('PERM_CONFIGURACION')")
    public ApiMessage deleteBranch(@PathVariable long id) {
        org.deactivateBranch(id);
        return ApiMessage.of("IGU-PER-0004-MSG-0001", "Sede dada de baja correctamente");
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAnyAuthority('PERM_CONFIGURACION','PERM_EMPLEADOS')")
    public List<Role> roles() { return org.listRoles(); }

    @GetMapping("/permissions")
    public List<Map<String, String>> permissions() {
        return Arrays.stream(Permission.values()).map(p -> Map.of("code", p.name(), "label", p.label())).toList();
    }

    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERM_CONFIGURACION')")
    public ApiMessage createRole(@RequestBody RoleCmd c) {
        return ApiMessage.of("IGU-PER-0001-MSG-0001", "Rol agregado correctamente", org.createRole(c));
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('PERM_CONFIGURACION')")
    public ApiMessage updateRole(@PathVariable long id, @RequestBody RoleCmd c) {
        return ApiMessage.of("IGU-PER-0001-MSG-0001", "Actualización de rol exitosa", org.updateRole(id, c));
    }

    @DeleteMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('PERM_CONFIGURACION')")
    public ApiMessage deleteRole(@PathVariable long id) {
        org.deactivateRole(id);
        return ApiMessage.of("IGU-PER-0002-MSG-0002", "Rol inhabilitado correctamente");
    }
}
