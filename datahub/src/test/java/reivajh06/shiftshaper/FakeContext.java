package reivajh06.shiftshaper;

import reivajh06.shiftshaper.infrastructure.http.EndpointContext;
import reivajh06.shiftshaper.infrastructure.http.HttpStatus;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** In-memory request/response for driving operators through EndpointHandler, as Javalin would. */
public class FakeContext implements EndpointContext {

	private final Map<String, String> pathParams = new HashMap<>();
	private final Map<String, List<String>> queryParams = new HashMap<>();
	private final Map<String, String> headers = new HashMap<>();
	private final Map<String, Object> session = new HashMap<>();
	private String body;
	public HttpStatus status;
	public String response;

	public FakeContext path(String name, String value) { pathParams.put(name, value); return this; }
	public FakeContext query(String name, String value) { queryParams.put(name, List.of(value)); return this; }
	public FakeContext body(String json) { body = json; return this; }
	public FakeContext withHeader(String name, String value) { headers.put(name, value); return this; }

	@Override public Map<String, String> pathParams() { return pathParams; }
	@Override public Map<String, List<String>> queryParams() { return queryParams; }
	@Override public void header(String name, String value) { headers.put(name, value); }
	@Override public String header(String name) { return headers.get(name); }
	@Override public String body() { return body; }
	@Override public void invalidateSession() { session.clear(); }
	@Override public void sessionAttribute(String name, Object value) { session.put(name, value); }
	@SuppressWarnings("unchecked") @Override public <V> V sessionAttribute(String name) { return (V) session.get(name); }
	@Override public EndpointContext setStatus(HttpStatus status) { this.status = status; return this; }
	@Override public void sendResponse(String response) { this.response = response; }
}
