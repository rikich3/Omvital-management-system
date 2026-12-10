package pe.omvital.oms.clinico.presentation;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import pe.omvital.oms.clinico.application.ClinicalService;
import pe.omvital.oms.clinico.application.ClinicalService.*;
import pe.omvital.oms.clinico.domain.*;
import pe.omvital.oms.personal.api.PersonalDirectory;
import pe.omvital.oms.shared.security.CurrentUser;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/clinical")
public class ClinicalController {
    private final ClinicalService service;
    private final PersonalDirectory personal;

    public ClinicalController(ClinicalService service, PersonalDirectory personal) {
        this.service = service;
        this.personal = personal;
    }

    /** Búsqueda de pacientes: disponible para caja (venta por DNI) y personal clínico. */
    @GetMapping("/patients")
    @PreAuthorize("hasAnyAuthority('PERM_CLINICO','PERM_VENTAS')")
    public List<Paciente> search(@RequestParam(required = false) String q, @RequestParam(required = false) Long sedeId) {
        return service.searchPatients(CurrentUser.sedeForRead(sedeId), q);
    }

    @PostMapping("/patients")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyAuthority('PERM_CLINICO','PERM_VENTAS')")
    public Paciente create(@RequestBody PatientCmd cmd, @RequestParam(required = false) Long sedeId) {
        return service.createPatient(cmd, CurrentUser.sedeForWrite(sedeId));
    }

    @PutMapping("/patients/{id}")
    @PreAuthorize("hasAuthority('PERM_CLINICO')")
    public Paciente update(@PathVariable long id, @RequestBody PatientCmd cmd) { return service.updatePatient(id, cmd); }

    @GetMapping("/patients/{id}")
    @PreAuthorize("hasAnyAuthority('PERM_CLINICO','PERM_VENTAS')")
    public PatientFile file(@PathVariable long id) { return service.patientFile(id); }

    public record EvalReq(Long therapistId, String notes) {}

    @PostMapping("/patients/{id}/evaluations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyAuthority('PERM_CLINICO','PERM_VENTAS')")
    public Evaluacion evaluate(@PathVariable long id, @RequestBody EvalReq r, @RequestParam(required = false) Long sedeId) {
        return service.registerEvaluation(id, r.therapistId(), r.notes(), CurrentUser.sedeForWrite(sedeId));
    }

    public record SessionReq(Long citaId, Long therapistId, Integer painLevel, String evolution) {}

    @PostMapping("/patients/{id}/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERM_CLINICO')")
    public SesionTratamiento session(@PathVariable long id, @RequestBody SessionReq r) {
        Long therapist = r.therapistId() != null ? r.therapistId() : CurrentUser.get().employeeId();
        return service.registerSession(id, r.citaId(), therapist, r.painLevel(), r.evolution());
    }

    @GetMapping("/appointments")
    @PreAuthorize("hasAnyAuthority('PERM_CLINICO','PERM_VENTAS')")
    public List<AgendaItem> agenda(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                   @RequestParam(required = false) Long sedeId) {
        return service.agenda(CurrentUser.sedeForRead(sedeId), from, to);
    }

    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyAuthority('PERM_CLINICO','PERM_VENTAS')")
    public AgendaItem book(@RequestBody BookCmd cmd, @RequestParam(required = false) Long sedeId) {
        return service.book(cmd, CurrentUser.sedeForWrite(sedeId));
    }

    public record StatusReq(String status) {}

    @PatchMapping("/appointments/{id}/status")
    @PreAuthorize("hasAnyAuthority('PERM_CLINICO','PERM_VENTAS')")
    public AgendaItem status(@PathVariable long id, @RequestBody StatusReq r) { return service.changeStatus(id, r.status()); }

    @GetMapping("/therapists")
    @PreAuthorize("hasAnyAuthority('PERM_CLINICO','PERM_VENTAS','PERM_TURNOS')")
    public List<PersonalDirectory.EmployeeView> therapists(@RequestParam(required = false) Long sedeId) {
        return personal.clinicalStaff(CurrentUser.sedeForRead(sedeId));
    }

    @GetMapping("/therapist-blocks")
    @PreAuthorize("hasAnyAuthority('PERM_CLINICO','PERM_VENTAS','PERM_INCIDENCIAS')")
    public List<TherapistBlock> blocks(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.blocksBetween(from, to);
    }
}
