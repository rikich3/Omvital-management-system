package pe.omvital.oms.personal.presentation;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import pe.omvital.oms.personal.application.ShiftService;
import pe.omvital.oms.personal.application.ShiftService.*;
import pe.omvital.oms.shared.security.CurrentUser;
import pe.omvital.oms.shared.web.ApiMessage;

import java.util.List;

/** ShiftController — IGU-PER-0016 (asignar), IGU-PER-0017 (eliminar), IGU-PER-0037 (modificar). */
@RestController
@RequestMapping("/api/personal/shifts")
@PreAuthorize("hasAuthority('PERM_TURNOS')")
public class ShiftController {
    private final ShiftService service;

    public ShiftController(ShiftService service) { this.service = service; }

    @GetMapping
    public List<ShiftRow> list(@RequestParam(required = false) Long sedeId) { return service.list(CurrentUser.sedeForRead(sedeId)); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiMessage assign(@RequestBody ShiftCmd c) {
        return ApiMessage.of("IGU-PER-0016-MSG-0001", "Turno laboral registrado correctamente", service.assign(c).id);
    }

    @PutMapping("/{id}")
    public ApiMessage modify(@PathVariable long id, @RequestBody ShiftCmd c) {
        service.modify(id, c);
        return ApiMessage.of("IGU-PER-0037-MSG-0001", "Turno laboral actualizado correctamente");
    }

    @DeleteMapping("/{id}")
    public ApiMessage delete(@PathVariable long id) {
        service.delete(id);
        return ApiMessage.of("IGU-PER-0017-MSG-0001", "Turno laboral eliminado correctamente");
    }
}
