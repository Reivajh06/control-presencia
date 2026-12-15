package reivajh06.shiftshaper.infrastructure.javalin;

import io.javalin.http.Context;
import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;

import java.util.List;
import java.util.Map;

public class JavalinEndpointContext implements EndpointContext {

	public static JavalinEndpointContext of(Context ctx) {
		return new JavalinEndpointContext(ctx);
	}

	private final Context ctx;

	private JavalinEndpointContext(Context ctx) {
		this.ctx = ctx;
	}

	@Override
	public Map<String, String> pathParams() {
		return ctx.pathParamMap();
	}

	@Override
	public Map<String, List<String>> queryParams() {
		return ctx.queryParamMap();
	}

	@Override
	public void header(String name, String value) {
		ctx.header(name, value);
	}

	@Override
	public String header(String name) {
		return ctx.header(name);
	}

	@Override
	public String body() {
		return ctx.body();
	}

	@Override
	public EndpointContext setStatus(HttpStatus status) {
		ctx.status(status.code());
		return this;
	}

	@Override
	public void sendResponse(String response) {
		ctx.result(response);
	}

	@Override
	public void invalidateSession() {
		ctx.req().getSession().invalidate();
	}

	@Override
	public void sessionAttribute(String name, Object value) {
		ctx.sessionAttribute(name, value);
	}

	@Override
	public <V> V sessionAttribute(String name) {
		return ctx.sessionAttribute(name);
	}
}
