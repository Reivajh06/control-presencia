package reivajh06.shiftshaper.registration.operators.post;

import reivajh06.shiftshaper.architecture.domain.model.RegistrationToken;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.events.EventType;
import reivajh06.shiftshaper.architecture.ports.RegistrationDatabase;
import reivajh06.shiftshaper.registration.schemas.TokenGenerationResult;

import java.time.LocalDateTime;
import java.util.UUID;

public class GenerateTokenOperator implements EndpointOperator<Void, TokenGenerationResult> {

    private final EventBroker eventBroker;
    private final RegistrationDatabase database;

    public GenerateTokenOperator(RegistrationDatabase database, EventBroker eventBroker) {
        this.eventBroker = eventBroker;
        this.database = database;
    }

    @Override
    public TokenGenerationResult run(EndpointContext ctx, Void input) {
        RegistrationToken token = new RegistrationToken(UUID.randomUUID().toString(), LocalDateTime.now());
        eventBroker.publish(Event.of(EventType.TOKEN_CREATION, token));
        database.registerToken(token);
        return new TokenGenerationResult(token);
    }

    @Override
    public Void parseInput(String body) {
        return null;
    }
}
