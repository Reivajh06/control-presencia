package reivajh06.shiftshaper.registration.operators;

import reivajh06.shiftshaper.domain.model.RegistrationToken;
import reivajh06.shiftshaper.http.EndpointContext;
import reivajh06.shiftshaper.http.EndpointOperator;
import reivajh06.shiftshaper.ports.Event;
import reivajh06.shiftshaper.ports.EventBroker;
import reivajh06.shiftshaper.ports.EventType;
import reivajh06.shiftshaper.ports.RegistrationDatabase;
import reivajh06.shiftshaper.registration.schemas.TokenGenerationResult;

import java.time.LocalDateTime;
import java.util.UUID;

public class GenerateToken implements EndpointOperator<Void, TokenGenerationResult> {

    private final EventBroker eventBroker;
    private final RegistrationDatabase database;

    public GenerateToken(EventBroker eventBroker, RegistrationDatabase database) {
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
