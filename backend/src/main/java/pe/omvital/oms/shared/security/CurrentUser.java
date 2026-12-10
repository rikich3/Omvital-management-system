package pe.omvital.oms.shared.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import pe.omvital.oms.shared.domain.DomainException;

/**
 * Acceso al usuario actual y resolución del contexto de sede.
 * Perfiles sin alcance multi-sede quedan SIEMPRE restringidos al sede_id del token (Observación 2).
 */
public final class CurrentUser {
    private CurrentUser() {}

    public static AuthUser get() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !(a.getPrincipal() instanceof AuthUser u)) throw new DomainException(401, "AUTH-0401", "Sesión no válida");
        return u;
    }

    /** Sede para consultas: null = todas (solo gerencia). */
    public static Long sedeForRead(Long requested) {
        AuthUser u = get();
        return u.allBranches() ? requested : Long.valueOf(u.sedeId());
    }

    /** Sede para escrituras: nunca null. */
    public static long sedeForWrite(Long requested) {
        AuthUser u = get();
        if (u.allBranches() && requested != null) return requested;
        return u.sedeId();
    }

    public static String username() { return get().username(); }
}
