package pe.omvital.oms.personal.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.personal.domain.*;
import pe.omvital.oms.personal.domain.PersonalRepositories.*;
import pe.omvital.oms.shared.domain.DomainException;
import pe.omvital.oms.shared.security.AuthUser;
import pe.omvital.oms.shared.security.JwtService;

import java.util.List;

/** Emisión de JWT con claims de rol, permisos y sede base (EDU-0008). */
@Service
@Transactional(readOnly = true)
public class AuthService {
    private final AppUserRepository users;
    private final RoleRepository roles;
    private final BranchRepository branches;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(AppUserRepository users, RoleRepository roles, BranchRepository branches, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.roles = roles;
        this.branches = branches;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    public record Session(String token, Profile profile) {}
    public record Profile(String username, String displayName, String role, List<String> permissions,
                          boolean allBranches, long sedeId, String sedeName, Long employeeId) {}

    public Session login(String username, String password) {
        AppUser u = users.findByUsernameAndActiveTrue(username == null ? "" : username.trim().toLowerCase())
                .filter(x -> encoder.matches(password == null ? "" : password, x.passwordHash))
                .orElseThrow(() -> new DomainException(401, "LOG-0001", "Usuario o contraseña incorrectos"));
        Role r = roles.findById(u.roleId).filter(x -> x.active)
                .orElseThrow(() -> new DomainException(403, "LOG-0002", "Tu rol fue inhabilitado. Consulta con gerencia."));
        AuthUser au = new AuthUser(u.id, u.username, u.displayName, r.name, r.permissions(), r.allBranches, u.branchId, u.employeeId);
        return new Session(jwt.issue(au), profile(au));
    }

    public Profile profile(AuthUser au) {
        String sede = branches.findById(au.sedeId()).map(b -> b.name).orElse("—");
        return new Profile(au.username(), au.displayName(), au.roleName(), au.permissions().stream().sorted().toList(),
                au.allBranches(), au.sedeId(), sede, au.employeeId());
    }
}
