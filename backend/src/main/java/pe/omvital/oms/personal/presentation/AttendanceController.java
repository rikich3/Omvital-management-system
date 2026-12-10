package pe.omvital.oms.personal.presentation;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import pe.omvital.oms.personal.application.AttendanceService;
import pe.omvital.oms.personal.application.AttendanceService.*;
import pe.omvital.oms.personal.domain.BiometricDevice;
import pe.omvital.oms.shared.domain.Clock;
import pe.omvital.oms.shared.security.CurrentUser;
import pe.omvital.oms.shared.web.ApiMessage;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Attendance & BioCtrl — marcaciones ZKTeco (tiempo real y lote offline) e historial. */
@RestController
@RequestMapping("/api/personal/attendance")
public class AttendanceController {
    private final AttendanceService service;

    public AttendanceController(AttendanceService service) { this.service = service; }

    // ------- Endpoints del reloj biométrico (BiometricTokenGuard vía X-Device-Key) -------
    public record BioReq(Long employeeId, LocalDateTime markedAt) {}

    @PostMapping("/biometric")
    public ResponseEntity<Map<String, Object>> biometric(@RequestHeader(value = "X-Device-Key", required = false) String key,
                                                         @RequestBody BioReq r) {
        BiometricDevice d = service.authenticateDevice(key);
        if (r.employeeId() == null) return ResponseEntity.status(401).body(Map.of("code", "DVC-0402", "message", "Huella no reconocida"));
        MarkResult res = service.registerMark(r.employeeId(), d.branchId, r.markedAt() != null ? r.markedAt() : Clock.now(), "BIOMETRICO");
        int status = switch (res.outcome()) {
            case CLOCK_IN, CLOCK_OUT, DUPLICATE -> 200;
            case ALREADY_CLOSED -> 409;
            case UNKNOWN_EMPLOYEE -> 404;
        };
        return ResponseEntity.status(status).body(Map.of("outcome", res.outcome(), "device", d.code,
                "employee", res.employeeName() == null ? "" : res.employeeName(), "tardinessMinutes", res.tardinessMinutes()));
    }

    public record BatchReq(List<BatchMark> marks) {}

    @PostMapping("/sync-batch")
    public BatchResult sync(@RequestHeader(value = "X-Device-Key", required = false) String key, @RequestBody BatchReq r) {
        BiometricDevice d = service.authenticateDevice(key);
        return service.syncBatch(d.branchId, r.marks());
    }

    // ------- Endpoints administrativos -------
    public record ManualReq(Long employeeId, Long branchId, LocalDateTime markedAt) {}

    @PostMapping("/manual")
    @PreAuthorize("hasAuthority('PERM_TURNOS')")
    public ApiMessage manual(@RequestBody ManualReq r) {
        long branch = CurrentUser.sedeForWrite(r.branchId());
        MarkResult res = service.registerMark(r.employeeId(), branch, r.markedAt() != null ? r.markedAt() : Clock.now(), "MANUAL");
        return switch (res.outcome()) {
            case CLOCK_IN -> ApiMessage.of("PER-MARK-IN", "Entrada registrada para " + res.employeeName(), res);
            case CLOCK_OUT -> ApiMessage.of("PER-MARK-OUT", "Salida registrada para " + res.employeeName(), res);
            case DUPLICATE -> ApiMessage.of("PER-MARK-DUP", "Esa marca ya estaba registrada", res);
            case ALREADY_CLOSED -> throw new pe.omvital.oms.shared.domain.DomainException(409, "PER-0423", "El empleado ya registró entrada y salida hoy");
            case UNKNOWN_EMPLOYEE -> throw new pe.omvital.oms.shared.domain.DomainException(404, "PER-0404", "Empleado no encontrado o inactivo");
        };
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_TURNOS')")
    public List<AttendanceRow> history(@RequestParam(required = false) Long employeeId, @RequestParam(required = false) Long sedeId,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.history(employeeId, CurrentUser.sedeForRead(sedeId), from, to);
    }

    @GetMapping("/today")
    @PreAuthorize("hasAnyAuthority('PERM_TURNOS','PERM_REPORTES')")
    public List<TodayRow> today(@RequestParam(required = false) Long sedeId) { return service.today(CurrentUser.sedeForRead(sedeId)); }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_TURNOS')")
    public ApiMessage modify(@PathVariable long id, @RequestBody ModifyCmd c) {
        return ApiMessage.of("IGU-PER-0012-MSG-0002", "Marcación actualizada correctamente", service.modify(id, c));
    }

    public record CompensateReq(double hours) {}

    @PostMapping("/{id}/compensate")
    @PreAuthorize("hasAuthority('PERM_TURNOS')")
    public ApiMessage compensate(@PathVariable long id, @RequestBody CompensateReq r) {
        return ApiMessage.of("IGU-PER-0012-MSG-0004", "Bolsa de horas actualizada correctamente", service.compensate(id, r.hours()));
    }
}
