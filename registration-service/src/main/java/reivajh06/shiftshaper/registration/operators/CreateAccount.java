package reivajh06.shiftshaper.registration.operators;

import reivajh06.shiftshaper.http.EndpointContext;
import reivajh06.shiftshaper.http.EndpointOperator;
import reivajh06.shiftshaper.registration.schemas.AccountCreationRequest;

public class CreateAccount implements EndpointOperator<AccountCreationRequest, Void> {

	@Override
	public Void run(EndpointContext ctx, AccountCreationRequest accountDetails) {
		return null;
	}
}
