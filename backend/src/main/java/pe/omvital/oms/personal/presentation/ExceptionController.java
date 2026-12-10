package pe.omvital.oms.personal.presentation;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import pe.omvital.oms.personal.application.ExceptionService;
import pe.omvital.oms.personal.application.ExceptionService.*;
import pe.omvital.oms.personal.domain.WorkException;
import pe.omvital.oms.shared.domain.DomainException;
import pe.omvital.oms.shared.web.ApiMessage;

import java.util.List;

/** ExceptionController — permisos (IGU-PER-0007..0009), faltas (0019..0021) y vacaciones (0029..0031). */
@RestController
@RequestMapping("/api/personal/exceptions")
@PreAuthorize("hasAuthority('PERM_INCIDENCIAS')")
public class ExceptionController {
    private final ExceptionService service;

    public ExceptionController(ExceptionService service) { this.service = service; }

    private static String kind(String k) {
        return switch (k == null ? "" : k.toUpperCase()) {
            case "PERMISO", "PERMISOS" -> WorkException.PERMISO;
            case "FALTA", "FALTAS" -> WorkException.FALTA;
            case "VACACIONES" -> WorkException.VACACIONES;
            default -> throw DomainException.badRequest("PER-0400", "Tipo de incidencia inválido");
        };
    }

    private static String label(String kind) {
        return switch (kind) { case WorkException.FALTA -> "Falta laboral"; case WorkException.VACACIONES -> "Vacación"; default -> "Permiso laboral"; };
    }

    @GetMapping
    public List<ExceptionRow> list(@RequestParam String kind) { return service.list(kind(kind)); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiMessage create(@RequestParam String kind, @RequestBody ExceptionCmd c) {
        String k = kind(kind);
        return ApiMessage.of("PER-EXC-0001", label(k) + " registrada correctamente", service.create(k, c));
    }

    @PutMapping("/{id}")
    public ApiMessage update(@PathVariable long id, @RequestBody ExceptionCmd c) {
        ExceptionRow r = service.update(id, c);
        return ApiMessage.of("PER-EXC-0002", label(r.kind()) + " actualizada correctamente", r);
    }

    @PatchMapping("/{id}/approve")
    public ApiMessage approve(@PathVariable long id) {
        return ApiMessage.of("PER-EXC-0003", "Incidencia aprobada: la agenda clínica quedó bloqueada en esas fechas", service.decide(id, true));
    }

    @PatchMapping("/{id}/reject")
    public ApiMessage reject(@PathVariable long id) {
        return ApiMessage.of("PER-EXC-0004", "Incidencia rechazada", service.decide(id, false));
    }

    @DeleteMapping("/{id}")
    public ApiMessage delete(@PathVariable long id) {
        service.delete(id);
        return ApiMessage.of("PER-EXC-0005", "Registro eliminado correctamente");
    }
}
