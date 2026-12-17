package reivajh06.shiftshaper.architecture.ports;

import reivajh06.shiftshaper.architecture.domain.model.ClockIn;
import reivajh06.shiftshaper.architecture.domain.model.Department;
import reivajh06.shiftshaper.architecture.domain.model.Employee;
import reivajh06.shiftshaper.architecture.domain.model.Role;
import reivajh06.shiftshaper.architecture.domain.model.schedule.ScheduleTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ManagementDatabase {

	void init();

	void registerClockIn(ClockIn clockIn);

	void registerRole(Role role);

	void removeRole(Role role);

	void registerDepartment(Department department);

	void removeDepartment(Department department);

	void registerEmployee(Employee employee);

	void removeEmployee(UUID employeeId);

	void registerTemplate(ScheduleTemplate template);

	void removeTemplate(String name);

	Optional<Role> role(String roleName);

	Optional<Department> department(String departmentName);

	Optional<Employee> employee(UUID employeeId);

	Optional<ScheduleTemplate> template(String templateName);

	List<Role> roles();

	List<Department> departments();

	List<Employee> employees();

	List<ClockIn> clockInsOf(UUID employeeId);

	Optional<ClockIn> lastClockInOf(UUID employeeId);

	List<ScheduleTemplate> templates();
}
