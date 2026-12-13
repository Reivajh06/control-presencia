package reivajh06.shiftshaper.domain.model;

import java.util.UUID;

public record Account(
		UUID employeeId,
		String username,
		UUID hashPassword,
		AccountRole accountRole
) {
}
