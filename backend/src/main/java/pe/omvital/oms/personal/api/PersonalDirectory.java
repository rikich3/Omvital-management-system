package pe.omvital.oms.personal.api;

import java.util.List;
import java.util.Optional;

/** Puerto público de consulta del módulo Personal (sedes y personal), usado in-process por otros módulos. */
public interface PersonalDirectory {
    record BranchView(long id, String name, String address, boolean active) {}
    record EmployeeView(long id, String fullName, String employeeType, long branchId, boolean active) {}

    List<BranchView> branches();
    Optional<BranchView> branch(long id);
    Optional<EmployeeView> employee(long id);
    /** Personal clínico (fisioterapeutas, técnicos, practicantes) activo, opcionalmente por sede. */
    List<EmployeeView> clinicalStaff(Long branchId);
}
