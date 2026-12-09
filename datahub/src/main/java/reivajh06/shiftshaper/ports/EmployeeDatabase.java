package reivajh06.shiftshaper.ports;

import reivajh06.shiftshaper.domain.model.Employee;
import reivajh06.shiftshaper.domain.model.Role;

import java.util.UUID;

public interface EmployeeDatabase {

	void registerEmployee(Employee employee);

	void removeEmployee(UUID employeeId);

	Employee employee(UUID employeeId);

	boolean existsEmployee(Employee employee);

	void registerRole(Role role);

	void removeRole(Role role);

	boolean roleExists(Role role);
}
