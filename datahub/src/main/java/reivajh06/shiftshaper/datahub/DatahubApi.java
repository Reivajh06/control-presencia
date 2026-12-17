package reivajh06.shiftshaper.datahub;

import io.javalin.config.JavalinConfig;
import reivajh06.shiftshaper.architecture.ports.Datalake;
import reivajh06.shiftshaper.datahub.operators.EmployeeHistoryOperator;
import reivajh06.shiftshaper.infrastructure.http.EndpointHandler;
import reivajh06.shiftshaper.infrastructure.javalin.JavalinApi;
import reivajh06.shiftshaper.infrastructure.javalin.JavalinEndpointContext;

public class DatahubApi extends JavalinApi {

	private static final int DEFAULT_PORT = 6464;

	private final Datalake datalake;

	public DatahubApi(int port, Datalake datalake) {
		super(port);
		this.datalake = datalake;
	}

	public DatahubApi(Datalake datalake) {
		super(DEFAULT_PORT);
		this.datalake = datalake;
	}

	@Override
	protected void configureEndpoints(JavalinConfig config) {
		config.routes.get("/api/datahub/history/{employeeId}", c -> EndpointHandler.of(new EmployeeHistoryOperator(datalake)).handle(JavalinEndpointContext.of(c)));
	}

	@Override
	protected int defaultPort() {
		return DEFAULT_PORT;
	}
}
