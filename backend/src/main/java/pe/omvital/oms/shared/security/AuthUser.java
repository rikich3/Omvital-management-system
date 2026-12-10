package pe.omvital.oms.shared.security;

import java.util.Set;

/** Principal autenticado reconstruido desde los claims del JWT (rol + sede_id). */
public record AuthUser(long userId, String username, String displayName, String roleName,
                       Set<String> permissions, boolean allBranches, long sedeId, Long employeeId) {
    public boolean can(Permission p) { return permissions.contains(p.name()); }
}
