package reivajh06.shiftshaper.manager;

import io.javalin.config.JavalinConfig;
import io.javalin.http.staticfiles.Location;
import reivajh06.shiftshaper.http.EndpointHandler;
import reivajh06.shiftshaper.javalin.JavalinApi;
import reivajh06.shiftshaper.ports.EventBroker;
import reivajh06.shiftshaper.ports.ManagementDatabase;

public class ManagementApi extends JavalinApi {

	public static final int DEFAULT_PORT = 6363;

	private ManagementDatabase managementDatabase;
	private EventBroker eventBroker;

	public ManagementApi(ManagementDatabase managementDatabase, EventBroker eventBroker) {
		super();
		this.managementDatabase = managementDatabase;
		this.eventBroker = eventBroker;
	}

	public ManagementApi(int port, ManagementDatabase managementDatabase, EventBroker eventBroker) {
		super(port);
		this.managementDatabase = managementDatabase;
		this.eventBroker = eventBroker;
	}

	@Override
	protected void configureEndpoints(JavalinConfig config) {
		config.staticFiles.add("/web", Location.CLASSPATH);
	}

	@Override
	protected int defaultPort() {
		return DEFAULT_PORT;
	}
}
