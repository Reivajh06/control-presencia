package reivajh06.shiftshaper.manager.schemas;

import reivajh06.shiftshaper.domain.model.Contract;
import reivajh06.shiftshaper.domain.model.Department;
import reivajh06.shiftshaper.domain.model.Role;
import reivajh06.shiftshaper.domain.model.schedule.Schedule;

public record EmployeeCreationRequest(
		String name,
		Role role,
		Department department,
		Contract contract,
		Schedule schedule
) {
}
