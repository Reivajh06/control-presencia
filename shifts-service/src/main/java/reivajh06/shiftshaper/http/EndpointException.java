package reivajh06.shiftshaper.http;

public class EndpointException extends RuntimeException {

	private final HttpStatus errorCode;

	public EndpointException(HttpStatus errorCode, String message, Throwable cause) {
		super(message, cause);
		this.errorCode = errorCode;
	}

	public EndpointException(HttpStatus errorCode, String message) {
		super(message);
		this.errorCode = errorCode;
	}

	public HttpStatus errorCode() {
		return errorCode;
	}
}
