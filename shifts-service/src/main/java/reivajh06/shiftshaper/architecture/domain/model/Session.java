package reivajh06.shiftshaper.architecture.domain.model;

import java.util.UUID;

public record Session(
		String token,
		UUID accountId,
		String username,
		AccountRole role
) {
}
