package reivajh06.shiftshaper.manager.schemas;

import reivajh06.shiftshaper.domain.model.Employee;

import java.util.List;

public record GetEmployeesResult(
		List<Employee> employees
) {
}
