package pe.omvital.oms.personal.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Puertos de salida de persistencia del módulo Personal (schema: personal). */
public final class PersonalRepositories {
    private PersonalRepositories() {}

    public interface BranchRepository {
        Branch save(Branch b);
        Optional<Branch> findById(Long id);
        List<Branch> findAllByOrderByIdAsc();
        List<Branch> findByActiveTrueOrderByIdAsc();
        boolean existsDuplicate(String name, String address, Long excludeId);
    }

    public interface RoleRepository {
        Role save(Role r);
        Optional<Role> findById(Long id);
        List<Role> findByActiveTrueOrderByIdAsc();
        boolean nameTaken(String name, Long excludeId);
    }

    public interface SpecializationRepository {
        Specialization save(Specialization s);
        List<Specialization> findAllByOrderByNameAsc();
        List<Specialization> findAllById(Iterable<Long> ids);
    }

    public interface EmployeeRepository {
        Employee save(Employee e);
        Optional<Employee> findById(Long id);
        boolean existsByIdNumber(String dni);
        List<Employee> findAllByOrderByActiveDescLastNameAsc();
        List<Employee> findByActiveTrueOrderByLastNameAsc();
        boolean existsByActiveTrue();
    }

    public interface AppUserRepository {
        AppUser save(AppUser u);
        Optional<AppUser> findByUsernameAndActiveTrue(String username);
        Optional<AppUser> findByEmployeeId(Long employeeId);
        boolean existsByUsername(String username);
        long countByRoleIdAndActiveTrue(Long roleId);
    }

    public interface ShiftRepository {
        ShiftAssignment save(ShiftAssignment s);
        Optional<ShiftAssignment> findById(Long id);
        List<ShiftAssignment> findByEmployeeIdAndActiveTrue(Long employeeId);
        List<ShiftAssignment> findByActiveTrue();
    }

    public interface AttendanceMarkRepository {
        AttendanceMark save(AttendanceMark m);
        boolean existsByEmployeeIdAndMarkedAtAndBranchId(Long employeeId, LocalDateTime markedAt, Long branchId);
    }

    public interface AttendanceRepository {
        Attendance save(Attendance a);
        Optional<Attendance> findById(Long id);
        Optional<Attendance> findByEmployeeIdAndWorkDate(Long employeeId, LocalDate date);
        List<Attendance> history(Long employeeId, Long branchId, LocalDate from, LocalDate to);
        List<Attendance> findByWorkDate(LocalDate date);
    }

    public interface HourBankRepository {
        HourBank save(HourBank h);
        Optional<HourBank> findById(Long employeeId);
    }

    public interface ExceptionRepository {
        WorkException save(WorkException e);
        Optional<WorkException> findById(Long id);
        List<WorkException> findByKindAndActiveTrueOrderByStartDateDesc(String kind);
        boolean existsAbsence(Long employeeId, LocalDate date);
        List<WorkException> activeOn(LocalDate date);
    }

    public interface DeviceRepository {
        Optional<BiometricDevice> findByApiKeyAndActiveTrue(String apiKey);
    }
}
