package reivajh06.shiftshaper.architecture.domain.model;

import java.util.UUID;

public record ClockIn(
		UUID id,
		UUID employeeId,
		ClockInType type,
		String timestamp,
		Origin origin
) {
}
