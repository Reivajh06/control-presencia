package reivajh06.shiftshaper.infrastructure.http;

import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface EndpointContext {

	Map<String, String> pathParams();

	Map<String, List<String>> queryParams();

	void header(String name, String value);

	String header(String name);

	String body();

	void invalidateSession();

	void sessionAttribute(String name, Object value);

	<V> V sessionAttribute(String name);

	EndpointContext setStatus(HttpStatus status);

	void sendResponse(String response);

	default UUID uuidPathParam(String name) {
		String value = pathParams().get(name);
		if(value == null) throw new EndpointException(HttpStatus.BAD_REQUEST, "Path parameter %s is required".formatted(name));

		try {
			return UUID.fromString(value);

		} catch(IllegalArgumentException e) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "%s is not a valid %s".formatted(value, name), e);
		}
	}
}
