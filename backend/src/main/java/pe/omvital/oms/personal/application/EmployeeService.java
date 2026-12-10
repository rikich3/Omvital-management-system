package pe.omvital.oms.personal.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.clinico.api.ClinicalFacade;
import pe.omvital.oms.personal.domain.*;
import pe.omvital.oms.personal.domain.PersonalRepositories.*;
import pe.omvital.oms.shared.domain.DomainException;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Fichas de personal y especialidades (EDU-0004, EDU-0018). ESP-PER-0027..0030. */
@Service
@Transactional
public class EmployeeService {
    private final EmployeeRepository employees;
    private final RoleRepository roles;
    private final BranchRepository branches;
    private final SpecializationRepository specializations;
    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final ClinicalFacade clinical;
    private final Path uploads;

    public EmployeeService(EmployeeRepository employees, RoleRepository roles, BranchRepository branches,
                           SpecializationRepository specializations, AppUserRepository users, PasswordEncoder encoder,
                           ClinicalFacade clinical, @Value("${oms.uploads-dir}") String uploadsDir) {
        this.employees = employees;
        this.roles = roles;
        this.branches = branches;
        this.specializations = specializations;
        this.users = users;
        this.encoder = encoder;
        this.clinical = clinical;
        this.uploads = Path.of(uploadsDir, "certificates");
    }

    public record EmployeeCmd(String idNumber, String firstName, String lastName, String phone, String email, String address,
                              String contractType, String employeeType, String scheduleLabel, Long roleId, Long branchId,
                              List<Long> specializationIds, String username, String password) {}

    public record EmployeeRow(long id, String idNumber, String firstName, String lastName, String fullName, String phone,
                              String email, String address, String contractType, String employeeType, String scheduleLabel,
                              long roleId, String roleName, long branchId, String branchName, List<String> specializations,
                              List<Long> specializationIds, boolean hasCertificate, boolean active, String username) {}

    @Transactional(readOnly = true)
    public List<EmployeeRow> list() {
        Map<Long, String> roleNames = new HashMap<>();
        roles.findByActiveTrueOrderByIdAsc().forEach(r -> roleNames.put(r.id, r.name));
        Map<Long, String> branchNames = new HashMap<>();
        branches.findAllByOrderByIdAsc().forEach(b -> branchNames.put(b.id, b.name));
        return employees.findAllByOrderByActiveDescLastNameAsc().stream().map(e -> row(e, roleNames, branchNames)).toList();
    }

    private EmployeeRow row(Employee e, Map<Long, String> roleNames, Map<Long, String> branchNames) {
        String username = users.findByEmployeeId(e.id).map(u -> u.username).orElse(null);
        return new EmployeeRow(e.id, e.idNumber, e.firstName, e.lastName, e.fullName(), e.phone, e.email, e.address,
                e.contractType, e.employeeType, e.scheduleLabel, e.roleId, roleNames.getOrDefault(e.roleId, "—"),
                e.branchId, branchNames.getOrDefault(e.branchId, "—"),
                e.specializations.stream().map(s -> s.name).sorted().toList(),
                e.specializations.stream().map(s -> s.id).toList(), e.certificateFile != null, e.active, username);
    }

    public Employee create(EmployeeCmd c) {
        if (c.idNumber() == null || !c.idNumber().matches("\\d{8}"))
            throw DomainException.badRequest("IGU-PER-0027-MSG-0003", "El DNI debe tener exactamente 8 dígitos");
        if (c.phone() != null && !c.phone().isBlank() && !c.phone().matches("9\\d{8}"))
            throw DomainException.badRequest("IGU-PER-0027-MSG-0004", "El celular debe tener 9 dígitos y empezar con 9");
        if (blank(c.firstName()) || blank(c.lastName()))
            throw DomainException.badRequest("IGU-PER-0027-MSG-0005", "Nombres y apellidos son obligatorios");
        if (employees.existsByIdNumber(c.idNumber()))
            throw DomainException.conflict("IGU-PER-0027-MSG-0002", "El DNI ingresado ya se encuentra registrado");
        Employee e = new Employee();
        e.idNumber = c.idNumber();
        e.firstName = c.firstName().trim();
        e.lastName = c.lastName().trim();
        e.phone = c.phone();
        e.email = c.email();
        e.address = c.address();
        applyContract(e, c);
        e = employees.save(e);
        if (!blank(c.username())) createUser(e, c.username(), c.password());
        return e;
    }

    /** ESP-PER-0029: los datos personales quedan en solo lectura; se actualiza la información contractual. */
    public Employee update(long id, EmployeeCmd c) {
        Employee e = employees.findById(id).orElseThrow(() -> DomainException.notFound("PER-0404", "Empleado no encontrado"));
        if (c.phone() != null && !c.phone().isBlank() && !c.phone().matches("9\\d{8}"))
            throw DomainException.badRequest("IGU-PER-0027-MSG-0004", "El celular debe tener 9 dígitos y empezar con 9");
        e.phone = c.phone();
        e.email = c.email();
        e.address = c.address();
        applyContract(e, c);
        e = employees.save(e);
        Employee saved = e;
        users.findByEmployeeId(e.id).ifPresent(u -> {
            u.roleId = saved.roleId;
            u.branchId = saved.branchId;
            if (!blank(c.password())) u.passwordHash = encoder.encode(c.password());
            users.save(u);
        });
        if (users.findByEmployeeId(e.id).isEmpty() && !blank(c.username())) createUser(e, c.username(), c.password());
        return e;
    }

    private void applyContract(Employee e, EmployeeCmd c) {
        if (c.employeeType() == null || !Employee.TYPES.contains(c.employeeType()))
            throw DomainException.badRequest("PER-0402", "Selecciona un tipo de empleado válido");
        if (c.contractType() == null || !Employee.CONTRACTS.contains(c.contractType()))
            throw DomainException.badRequest("PER-0403", "Selecciona una modalidad de contrato válida");
        if (c.roleId() == null || roles.findById(c.roleId()).filter(r -> r.active).isEmpty())
            throw DomainException.badRequest("PER-0405", "Selecciona un rol vigente");
        if (c.branchId() == null || branches.findById(c.branchId()).filter(b -> b.active).isEmpty())
            throw DomainException.badRequest("PER-0406", "Selecciona una sede activa");
        e.contractType = c.contractType();
        e.employeeType = c.employeeType();
        e.scheduleLabel = c.scheduleLabel();
        e.roleId = c.roleId();
        e.branchId = c.branchId();
        e.specializations.clear();
        if (c.specializationIds() != null && !c.specializationIds().isEmpty())
            e.specializations.addAll(specializations.findAllById(c.specializationIds()));
    }

    private void createUser(Employee e, String username, String password) {
        String uname = username.trim().toLowerCase();
        if (!uname.matches("[a-z0-9._-]{3,40}")) throw DomainException.badRequest("PER-0407", "Usuario inválido: usa letras, números, punto o guion (3-40)");
        if (password == null || password.length() < 8) throw DomainException.badRequest("PER-0408", "La contraseña debe tener al menos 8 caracteres");
        if (users.existsByUsername(uname)) throw DomainException.conflict("PER-0409", "Ese nombre de usuario ya está en uso");
        AppUser u = new AppUser();
        u.username = uname;
        u.passwordHash = encoder.encode(password);
        u.displayName = e.firstName + " " + e.lastName;
        u.employeeId = e.id;
        u.roleId = e.roleId;
        u.branchId = e.branchId;
        users.save(u);
    }

    /** ESP-PER-0030: baja lógica + desactivación del acceso clínico (in-process). */
    public void deactivate(long id) {
        Employee e = employees.findById(id).orElseThrow(() -> DomainException.notFound("PER-0404", "Empleado no encontrado"));
        if (!e.active) throw DomainException.conflict("PER-0414", "El empleado ya se encuentra dado de baja");
        e.active = false;
        employees.save(e);
        users.findByEmployeeId(id).ifPresent(u -> { u.active = false; users.save(u); });
        clinical.deactivateTherapist(id);
    }

    public void uploadCertificate(long id, byte[] pdf) {
        Employee e = employees.findById(id).orElseThrow(() -> DomainException.notFound("PER-0404", "Empleado no encontrado"));
        if (!e.requiresCertificate())
            throw DomainException.badRequest("PER-0415", "Solo fisioterapeutas y técnicos adjuntan certificado de especialidad");
        if (pdf == null || pdf.length < 5 || !new String(pdf, 0, 5).equals("%PDF-"))
            throw DomainException.badRequest("PER-0416", "El certificado debe ser un archivo PDF válido");
        try {
            Files.createDirectories(uploads);
            Path target = uploads.resolve("emp-" + id + "-" + System.currentTimeMillis() + ".pdf");
            Files.write(target, pdf);
            e.certificateFile = target.getFileName().toString();
            employees.save(e);
        } catch (IOException ex) {
            throw new DomainException(500, "PER-0500", "No se pudo guardar el certificado");
        }
    }

    @Transactional(readOnly = true)
    public byte[] certificate(long id) {
        Employee e = employees.findById(id).orElseThrow(() -> DomainException.notFound("PER-0404", "Empleado no encontrado"));
        if (e.certificateFile == null) throw DomainException.notFound("PER-0417", "El empleado no tiene certificado adjunto");
        try { return Files.readAllBytes(uploads.resolve(e.certificateFile)); }
        catch (IOException ex) { throw DomainException.notFound("PER-0417", "Archivo de certificado no disponible"); }
    }

    @Transactional(readOnly = true)
    public List<Specialization> specializations() { return specializations.findAllByOrderByNameAsc(); }

    private static boolean blank(String s) { return s == null || s.isBlank(); }
}
