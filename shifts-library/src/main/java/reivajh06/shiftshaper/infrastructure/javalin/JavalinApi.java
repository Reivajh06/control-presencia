package reivajh06.shiftshaper.infrastructure.javalin;

import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;

public abstract class JavalinApi {

	private final int port;
	private Javalin server;

	public JavalinApi() {
		port = defaultPort();
	}

	public JavalinApi(int port) {
		this.port = port;
	}

	public void start() {
		server = Javalin.create(this::configureEndpoints);
		server.start(port);
	}

	public void stop() {
		server.stop();
	}

	protected abstract void configureEndpoints(JavalinConfig config);

	protected abstract int defaultPort();
}
