package reivajh06.shiftshaper.ports;

import reivajh06.shiftshaper.domain.model.Account;

import java.util.Optional;
import java.util.UUID;

public interface AccountDatabase extends AutoCloseable {

	void init();

	void registerAccount(Account account);

	void removeAccount(UUID employeeId);

	Optional<Account> account(String username);
}
