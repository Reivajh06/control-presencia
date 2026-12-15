package reivajh06.shiftshaper.registration.schemas;

import reivajh06.shiftshaper.architecture.domain.model.AccountRole;

import java.util.List;
import java.util.UUID;

public record AccountsResponse(
		List<AccountSummary> accounts
) {

	public record AccountSummary(
			UUID id,
			String username,
			AccountRole accountRole
	) {
	}
}
