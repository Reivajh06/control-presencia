package reivajh06.shiftshaper.registration.schemas;

import reivajh06.shiftshaper.domain.model.AccountRole;

public record LoginResult(
		String sessionToken,
		AccountRole role
) {
}
