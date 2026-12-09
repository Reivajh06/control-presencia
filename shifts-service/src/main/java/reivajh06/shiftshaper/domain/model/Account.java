package reivajh06.shiftshaper.domain.model;

import java.util.UUID;

public record Account(
		String username,
		UUID hashPassword,
		AccountRole accountRole
) {
}
