package reivajh06.shiftshaper.registration.schemas;

import java.util.Objects;

public record AccountCreationRequest(
		String username,
		String password,
		String registrationToken
) {
	public AccountCreationRequest {
		Objects.requireNonNull(username, "username is required");
		Objects.requireNonNull(password, "password is required");
		Objects.requireNonNull(registrationToken, "registrationToken is required");
	}
}
