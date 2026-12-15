package reivajh06.shiftshaper.manager.schemas;

import reivajh06.shiftshaper.architecture.domain.model.Employee;

import java.util.List;

public record GetEmployeesResult(
		List<Employee> employees
) {
}
