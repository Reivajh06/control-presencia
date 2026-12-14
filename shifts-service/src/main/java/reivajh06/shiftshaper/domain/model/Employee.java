package reivajh06.shiftshaper.domain.model;

import reivajh06.shiftshaper.domain.model.schedule.Schedule;

import java.util.UUID;

public record Employee(
		UUID id,
		UUID accountId,
		String name,
		Role role,
		Contract contract,
		Schedule schedule,
		Department department
) {
}
