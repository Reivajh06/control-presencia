package reivajh06.shiftshaper.domain.model;

import java.util.UUID;

public record Employee(
		UUID id,
		String name,
		Role role,
		Contract contract,
		Schedule schedule
) {
}
