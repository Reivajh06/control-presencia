package reivajh06.shiftshaper.registration.operators;

import reivajh06.shiftshaper.http.EndpointContext;
import reivajh06.shiftshaper.http.EndpointOperator;
import reivajh06.shiftshaper.ports.RegistrationDatabase;
import reivajh06.shiftshaper.registration.schemas.AccountsResponse;

public class GetAccounts implements EndpointOperator<Void, AccountsResponse> {

	private final RegistrationDatabase database;

	public GetAccounts(RegistrationDatabase database) {
		this.database = database;
	}

	@Override
	public AccountsResponse run(EndpointContext ctx, Void input) {
		return new AccountsResponse(database.accounts());
	}

	@Override
	public Void parseInput(String body) {
		return null;
	}
}
