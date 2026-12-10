package pe.omvital.oms.personal.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.personal.api.PersonalDirectory;
import pe.omvital.oms.personal.domain.Branch;
import pe.omvital.oms.personal.domain.Employee;
import pe.omvital.oms.personal.domain.PersonalRepositories.*;

import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
class PersonalDirectoryImpl implements PersonalDirectory {
    private final BranchRepository branches;
    private final EmployeeRepository employees;

    PersonalDirectoryImpl(BranchRepository branches, EmployeeRepository employees) {
        this.branches = branches;
        this.employees = employees;
    }

    private static BranchView view(Branch b) { return new BranchView(b.id, b.name, b.address, b.active); }
    private static EmployeeView view(Employee e) { return new EmployeeView(e.id, e.fullName(), e.employeeType, e.branchId, e.active); }

    @Override public List<BranchView> branches() { return branches.findByActiveTrueOrderByIdAsc().stream().map(PersonalDirectoryImpl::view).toList(); }
    @Override public Optional<BranchView> branch(long id) { return branches.findById(id).map(PersonalDirectoryImpl::view); }
    @Override public Optional<EmployeeView> employee(long id) { return employees.findById(id).map(PersonalDirectoryImpl::view); }

    @Override
    public List<EmployeeView> clinicalStaff(Long branchId) {
        return employees.findByActiveTrueOrderByLastNameAsc().stream()
                .filter(e -> Employee.CLINICAL_TYPES.contains(e.employeeType))
                .filter(e -> branchId == null || e.branchId.equals(branchId))
                .map(PersonalDirectoryImpl::view).toList();
    }
}
