package reivajh06.shiftshaper.manager.schemas;

import java.util.Objects;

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
	public EmployeeCreationRequest {
		Objects.requireNonNull(name, "name is required");
		Objects.requireNonNull(role, "role is required");
		Objects.requireNonNull(contract, "contract is required");
		Objects.requireNonNull(schedule, "schedule is required");
	}
}
