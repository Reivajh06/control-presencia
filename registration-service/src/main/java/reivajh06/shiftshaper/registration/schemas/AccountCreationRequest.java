package reivajh06.shiftshaper.registration.schemas;

public record AccountCreationRequest(
		String username,
		String password,
		String registrationToken
) {
}
