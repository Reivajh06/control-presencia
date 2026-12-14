package reivajh06.shiftshaper.registration.schemas;

import reivajh06.shiftshaper.domain.model.Account;

import java.util.List;

public record AccountsResponse(
		List<Account> accounts
) {
}
