package pe.omvital.oms.personal.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.omvital.oms.personal.domain.*;
import pe.omvital.oms.personal.domain.PersonalRepositories.*;

import java.time.LocalDate;
import java.util.List;

/** JpaPersonalAdapter: Spring Data implementa los puertos del dominio (schema: personal). */
final class JpaPersonalAdapters {
    private JpaPersonalAdapters() {}
}

interface JpaBranchRepository extends JpaRepository<Branch, Long>, BranchRepository {
    @Override
    @Query("""
        select count(b) > 0 from Branch b where b.active = true
           and lower(b.name) = lower(:name) and lower(b.address) = lower(:address)
           and (:excludeId is null or b.id <> :excludeId)
        """)
    boolean existsDuplicate(@Param("name") String name, @Param("address") String address, @Param("excludeId") Long excludeId);
}

interface JpaRoleRepository extends JpaRepository<Role, Long>, RoleRepository {
    @Override
    @Query("select count(r) > 0 from Role r where r.active = true and lower(r.name) = lower(:name) and (:excludeId is null or r.id <> :excludeId)")
    boolean nameTaken(@Param("name") String name, @Param("excludeId") Long excludeId);
}

interface JpaSpecializationRepository extends JpaRepository<Specialization, Long>, SpecializationRepository {}

interface JpaEmployeeRepository extends JpaRepository<Employee, Long>, EmployeeRepository {}

interface JpaAppUserRepository extends JpaRepository<AppUser, Long>, AppUserRepository {}

interface JpaShiftRepository extends JpaRepository<ShiftAssignment, Long>, ShiftRepository {}

interface JpaAttendanceMarkRepository extends JpaRepository<AttendanceMark, Long>, AttendanceMarkRepository {}

interface JpaAttendanceRepository extends JpaRepository<Attendance, Long>, AttendanceRepository {
    @Override
    @Query("""
        select a from Attendance a
         where (:employeeId is null or a.employeeId = :employeeId)
           and (:branchId is null or a.branchId = :branchId)
           and a.workDate between :from and :to
         order by a.workDate desc, a.clockIn desc
        """)
    List<Attendance> history(@Param("employeeId") Long employeeId, @Param("branchId") Long branchId,
                             @Param("from") LocalDate from, @Param("to") LocalDate to);
}

interface JpaHourBankRepository extends JpaRepository<HourBank, Long>, HourBankRepository {}

interface JpaExceptionRepository extends JpaRepository<WorkException, Long>, ExceptionRepository {
    @Override
    @Query("select count(e) > 0 from WorkException e where e.active = true and e.kind = 'FALTA' and e.employeeId = :employeeId and e.startDate = :date")
    boolean existsAbsence(@Param("employeeId") Long employeeId, @Param("date") LocalDate date);

    @Override
    @Query("select e from WorkException e where e.active = true and e.approvalStatus = 'APROBADO' and e.startDate <= :date and e.endDate >= :date")
    List<WorkException> activeOn(@Param("date") LocalDate date);
}

interface JpaDeviceRepository extends JpaRepository<BiometricDevice, Long>, DeviceRepository {}
