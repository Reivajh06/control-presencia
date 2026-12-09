package reivajh06.shiftshaper.manager;

import io.javalin.config.JavalinConfig;
import io.javalin.http.staticfiles.Location;
import reivajh06.shiftshaper.javalin.JavalinApi;

public class ManagementApi extends JavalinApi {

	public static final int DEFAULT_PORT = 6363;

	public ManagementApi() {
		super();
	}

	public ManagementApi(int port) {
		super(port);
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
