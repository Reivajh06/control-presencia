package reivajh06.shiftshaper.registration.schemas;

import java.util.Objects;

public record LoginRequest(
		String username,
		String password
) {
	public LoginRequest {
		Objects.requireNonNull(username, "username is required");
		Objects.requireNonNull(password, "password is required");
	}
}
