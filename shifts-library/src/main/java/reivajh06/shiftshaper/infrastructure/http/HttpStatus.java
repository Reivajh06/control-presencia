package reivajh06.shiftshaper.infrastructure.http;

public enum HttpStatus {

	NOT_FOUND(404),
	FORBIDDEN(403),
	OK(200),
	BAD_REQUEST(400),
	INTERNAL_SERVER_ERROR(500),
	CONFLICT(409),
	CREATED(201);

	private final int code;

	HttpStatus(int code) {
		this.code = code;
	}

	public int code() {
		return code;
	}
}
