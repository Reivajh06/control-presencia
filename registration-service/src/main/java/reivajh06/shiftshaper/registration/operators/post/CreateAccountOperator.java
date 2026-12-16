package reivajh06.shiftshaper.registration.operators.post;

import reivajh06.shiftshaper.infrastructure.JsonHandler;
import reivajh06.shiftshaper.infrastructure.ShaEncoder;
import reivajh06.shiftshaper.architecture.domain.model.Account;
import reivajh06.shiftshaper.architecture.domain.model.AccountRole;
import reivajh06.shiftshaper.architecture.domain.model.RegistrationToken;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.RegistrationDatabase;
import reivajh06.shiftshaper.registration.schemas.AccountCreationRequest;

import java.util.Optional;
import java.util.UUID;

public class CreateAccountOperator implements EndpointOperator<AccountCreationRequest, Void> {

	private final RegistrationDatabase registrationDatabase;
	private final EventBroker eventBroker;

	public CreateAccountOperator(RegistrationDatabase registrationDatabase, EventBroker eventBroker) {
		this.registrationDatabase = registrationDatabase;
		this.eventBroker = eventBroker;
	}

	@Override
	public Void run(EndpointContext ctx, AccountCreationRequest accountDetails) {
		if(registrationDatabase.account(accountDetails.username()).isPresent()) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Account with username %s already exists!".formatted(accountDetails.username()));
		}

		validateSpecifiedToken(accountDetails.registrationToken());

		Account account = new Account(
				UUID.randomUUID(),
				accountDetails.username(),
				ShaEncoder.encode(accountDetails.password()),
				registrationDatabase.accountsRegistered() == 0 ? AccountRole.ADMIN : AccountRole.EMPLOYEE
		);
		registrationDatabase.registerAccount(account);
		eventBroker.publish(Event.of(EventType.ACCOUNT_REGISTRATION, account));

		registrationDatabase.removeToken(accountDetails.registrationToken());

		return null;
	}

	@Override
	public AccountCreationRequest parseInput(String body) {
		AccountCreationRequest input;

		try {
			input = JsonHandler.deserialize(body, AccountCreationRequest.class);

		} catch(Exception e) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Request body is not valid JSON", e);
		}

		if(input == null) throw new EndpointException(HttpStatus.BAD_REQUEST, "Request body is required");

		return input;
	}

	private void validateSpecifiedToken(String specifiedToken) {
		Optional<RegistrationToken> token = registrationDatabase.token(specifiedToken);

		if(token.isEmpty()) {
			throw new EndpointException(HttpStatus.NOT_FOUND, "Specified token %s does not exist".formatted(specifiedToken));
		}

		if(token.get().isExpired()) {
			throw new EndpointException(HttpStatus.FORBIDDEN, "Specified token %s has expired".formatted(specifiedToken));
		}
	}
}
