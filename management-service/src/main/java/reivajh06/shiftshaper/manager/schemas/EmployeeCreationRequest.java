package reivajh06.shiftshaper.manager.schemas;

import reivajh06.shiftshaper.architecture.domain.model.Contract;
import reivajh06.shiftshaper.architecture.domain.model.Department;
import reivajh06.shiftshaper.architecture.domain.model.Role;
import reivajh06.shiftshaper.architecture.domain.model.schedule.Schedule;

public record EmployeeCreationRequest(
		String name,
		Role role,
		Department department,
		Contract contract,
		Schedule schedule
) {
}
