package reivajh06.shiftshaper.manager;

import io.javalin.config.JavalinConfig;
import io.javalin.http.staticfiles.Location;
import reivajh06.shiftshaper.javalin.JavalinApi;
import reivajh06.shiftshaper.ports.ManagementDatabase;

public class ManagementApi extends JavalinApi {

	public static final int DEFAULT_PORT = 6363;

	private ManagementDatabase managementDatabase;

	public ManagementApi(ManagementDatabase managementDatabase) {
		super();
		this.managementDatabase = managementDatabase;
	}

	public ManagementApi(int port, ManagementDatabase managementDatabase) {
		super(port);
		this.managementDatabase = managementDatabase;
	}

	@Override
	protected void configureEndpoints(JavalinConfig config) {
		config.staticFiles.add("resources/web", Location.CLASSPATH);
	}

	@Override
	protected int defaultPort() {
		return DEFAULT_PORT;
	}
}
