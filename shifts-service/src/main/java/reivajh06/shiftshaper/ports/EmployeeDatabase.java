package reivajh06.shiftshaper.ports;

import reivajh06.shiftshaper.domain.model.Account;
import reivajh06.shiftshaper.domain.model.Department;
import reivajh06.shiftshaper.domain.model.Employee;
import reivajh06.shiftshaper.domain.model.Role;

import java.util.Optional;
import java.util.UUID;

public interface EmployeeDatabase extends AutoCloseable {

	void start();

	void registerEmployee(Account account, Employee employee);

	void removeEmployee(UUID employeeId);

	Optional<Employee> employee(UUID employeeId);

	boolean existsEmployee(Employee employee);

	void registerRole(Role role);

	void removeRole(Role role);

	boolean roleExists(Role role);

	void registerDepartment(Department department);

	void removeDepartment(Department department);

	boolean departmentExists(Department department);
}
