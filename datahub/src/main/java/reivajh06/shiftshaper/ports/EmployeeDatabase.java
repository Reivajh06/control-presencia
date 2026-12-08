package reivajh06.shiftshaper.ports;

import reivajh06.shiftshaper.domain.model.Employee;

import java.util.UUID;

public interface EmployeeDatabase {

	void registerEmployee(Employee employee);

	void removeEmployee(UUID employeeId);

	Employee employee(UUID employeeId);

	boolean existsEmployee(Employee employee);
}
