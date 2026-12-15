package reivajh06.shiftshaper.architecture.domain.model;

import reivajh06.shiftshaper.architecture.domain.model.schedule.Schedule;

import java.util.UUID;

public record Employee(
		UUID id,
		String name,
		Role role,
		Contract contract,
		Schedule schedule,
		Department department
) {
}
