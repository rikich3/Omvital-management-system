package pe.omvital.oms.personal.presentation;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import pe.omvital.oms.personal.application.EmployeeService;
import pe.omvital.oms.personal.application.EmployeeService.*;
import pe.omvital.oms.personal.domain.Specialization;
import pe.omvital.oms.shared.web.ApiMessage;

import java.io.IOException;
import java.util.List;

/** Gestión de empleados: IGU-PER-0027 (formulario) e IGU-PER-0028 (listado). */
@RestController
@RequestMapping("/api/personal/employees")
public class EmployeeController {
    private final EmployeeService service;

    public EmployeeController(EmployeeService service) { this.service = service; }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('PERM_EMPLEADOS','PERM_TURNOS','PERM_INCIDENCIAS')")
    public List<EmployeeRow> list() { return service.list(); }

    @GetMapping("/specializations")
    @PreAuthorize("hasAuthority('PERM_EMPLEADOS')")
    public List<Specialization> specializations() { return service.specializations(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERM_EMPLEADOS')")
    public ApiMessage create(@RequestBody EmployeeCmd c) {
        var e = service.create(c);
        return ApiMessage.of("IGU-PER-0027-MSG-0001", "Empleado registrado correctamente", e.id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_EMPLEADOS')")
    public ApiMessage update(@PathVariable long id, @RequestBody EmployeeCmd c) {
        service.update(id, c);
        return ApiMessage.of("IGU-PER-0028-MSG-0002", "Actualización de empleado exitosa");
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_EMPLEADOS')")
    public ApiMessage deactivate(@PathVariable long id) {
        service.deactivate(id);
        return ApiMessage.of("IGU-PER-0028-MSG-0003", "Baja de empleado exitosa");
    }

    @PostMapping(value = "/{id}/certificate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('PERM_EMPLEADOS')")
    public ApiMessage upload(@PathVariable long id, @RequestParam("file") MultipartFile file) throws IOException {
        service.uploadCertificate(id, file.getBytes());
        return ApiMessage.of("IGU-PER-0027-MSG-0006", "Certificado adjuntado correctamente");
    }

    @GetMapping("/{id}/certificate")
    @PreAuthorize("hasAuthority('PERM_EMPLEADOS')")
    public ResponseEntity<byte[]> certificate(@PathVariable long id) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=certificado-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(service.certificate(id));
    }
}
