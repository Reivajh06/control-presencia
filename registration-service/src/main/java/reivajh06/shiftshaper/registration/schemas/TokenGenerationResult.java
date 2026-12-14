package reivajh06.shiftshaper.registration.schemas;

import reivajh06.shiftshaper.domain.model.RegistrationToken;

public record TokenGenerationResult(
        RegistrationToken token
) {
}
