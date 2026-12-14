package reivajh06.shiftshaper.ports;

import reivajh06.shiftshaper.domain.model.Account;
import reivajh06.shiftshaper.domain.model.RegistrationToken;
import reivajh06.shiftshaper.domain.model.Session;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RegistrationDatabase {

	void init();

	List<Account> accounts();

	void registerAccount(Account account);

	void removeAccount(UUID accountId);

	int accountsRegistered();

	void registerToken(RegistrationToken token);

	void removeToken(String token);

	Optional<Account> account(String username);

	Optional<RegistrationToken> token(String token);

	void registerSession(Session session);

	void removeSession(String token);

	Optional<Session> session(String token);
}
