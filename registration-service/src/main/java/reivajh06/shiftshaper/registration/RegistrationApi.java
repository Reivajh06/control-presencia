package reivajh06.shiftshaper.registration;

import io.javalin.config.JavalinConfig;
import io.javalin.http.staticfiles.Location;
import reivajh06.shiftshaper.infrastructure.http.EndpointHandler;
import reivajh06.shiftshaper.infrastructure.javalin.JavalinApi;
import reivajh06.shiftshaper.infrastructure.javalin.JavalinEndpointContext;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.ports.RegistrationDatabase;
import reivajh06.shiftshaper.registration.operators.delete.DeleteAccount;
import reivajh06.shiftshaper.registration.operators.get.GetAccounts;
import reivajh06.shiftshaper.registration.operators.post.CreateAccount;
import reivajh06.shiftshaper.registration.operators.post.GenerateToken;
import reivajh06.shiftshaper.registration.operators.post.Login;
import reivajh06.shiftshaper.registration.operators.post.Logout;

public class RegistrationApi extends JavalinApi {

	private static final int DEFAULT_PORT = 6262;

	private final RegistrationDatabase registrationDatabase;
	private final EventBroker eventBroker;

	public RegistrationApi(RegistrationDatabase registrationDatabase, EventBroker eventBroker) {
		this.registrationDatabase = registrationDatabase;
		this.eventBroker = eventBroker;
	}

	public RegistrationApi(int port, RegistrationDatabase registrationDatabase, EventBroker eventBroker) {
		super(port);
		this.registrationDatabase = registrationDatabase;
		this.eventBroker = eventBroker;
	}

	@Override
	protected void configureEndpoints(JavalinConfig config) {
		config.staticFiles.add("/web", Location.CLASSPATH);
		config.bundledPlugins.enableCors(cors -> cors.addRule(rule -> rule.anyHost()));

		config.routes.post("/api/registration/account", c -> EndpointHandler.of(new CreateAccount(registrationDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/registration/token", c -> EndpointHandler.of(new GenerateToken(registrationDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/registration/login", c -> EndpointHandler.of(new Login(registrationDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/registration/logout", c -> EndpointHandler.of(new Logout(registrationDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));

		config.routes.get("/api/registration/accounts", c -> EndpointHandler.of(new GetAccounts(registrationDatabase)).handle(JavalinEndpointContext.of(c)));

		config.routes.delete("/api/registration/account/{account_id}", c -> EndpointHandler.of(new DeleteAccount(registrationDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
	}

	@Override
	protected int defaultPort() {
		return DEFAULT_PORT;
	}
}
