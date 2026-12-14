package reivajh06.shiftshaper.domain.model;

import java.util.UUID;

public record Account(
		UUID id,
		String username,
		String hashPassword,
		AccountRole accountRole
) {
}
