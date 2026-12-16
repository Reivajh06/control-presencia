package reivajh06.shiftshaper.registration.operators.get;

import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.architecture.ports.RegistrationDatabase;
import reivajh06.shiftshaper.registration.schemas.AccountsResponse;

public class GetAccountsOperator implements EndpointOperator<Void, AccountsResponse> {

	private final RegistrationDatabase database;

	public GetAccountsOperator(RegistrationDatabase database) {
		this.database = database;
	}

	@Override
	public AccountsResponse run(EndpointContext ctx, Void input) {
		return new AccountsResponse(database.accounts().stream()
				.map(a -> new AccountsResponse.AccountSummary(a.id(), a.username(), a.accountRole()))
				.toList());
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
