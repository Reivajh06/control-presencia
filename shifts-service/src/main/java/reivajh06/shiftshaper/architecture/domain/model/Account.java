package reivajh06.shiftshaper.architecture.domain.model;

import java.util.UUID;

public record Account(
		UUID id,
		String username,
		String hashPassword,
		AccountRole accountRole
) {
}
