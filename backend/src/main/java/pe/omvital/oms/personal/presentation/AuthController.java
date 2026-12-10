package pe.omvital.oms.personal.presentation;

import org.springframework.web.bind.annotation.*;
import pe.omvital.oms.personal.application.AuthService;
import pe.omvital.oms.shared.security.CurrentUser;

/** IGU-LOG-0001: inicio de sesión y perfil del usuario actual. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    public record LoginReq(String username, String password) {}

    @PostMapping("/login")
    public AuthService.Session login(@RequestBody LoginReq r) { return auth.login(r.username(), r.password()); }

    @GetMapping("/me")
    public AuthService.Profile me() { return auth.profile(CurrentUser.get()); }
}
