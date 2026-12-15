package reivajh06.shiftshaper.manager.schemas;

import reivajh06.shiftshaper.architecture.domain.model.Department;

import java.util.List;

public record GetDepartmentsResult(
		List<Department> departments
) {
}
