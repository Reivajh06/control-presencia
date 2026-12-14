package reivajh06.shiftshaper.registration;

import io.javalin.config.JavalinConfig;
import io.javalin.http.staticfiles.Location;
import reivajh06.shiftshaper.http.EndpointHandler;
import reivajh06.shiftshaper.javalin.JavalinApi;
import reivajh06.shiftshaper.javalin.JavalinEndpointContext;
import reivajh06.shiftshaper.ports.RegistrationDatabase;
import reivajh06.shiftshaper.registration.operators.CreateAccount;

public class RegistrationApi extends JavalinApi {

	private static final int DEFAULT_PORT = 6262;

	private RegistrationDatabase registrationDatabase;

	public RegistrationApi(RegistrationDatabase registrationDatabase) {
		this.registrationDatabase = registrationDatabase;
	}

	public RegistrationApi(int port, RegistrationDatabase registrationDatabase) {
		super(port);
		this.registrationDatabase = registrationDatabase;
	}

	@Override
	protected void configureEndpoints(JavalinConfig config) {
		config.staticFiles.add("/resources/web", Location.CLASSPATH);

		config.routes.post("/api/registration/create", c -> EndpointHandler.of(new CreateAccount()).handle(JavalinEndpointContext.of(c)));
	}

	@Override
	protected int defaultPort() {
		return DEFAULT_PORT;
	}
}
