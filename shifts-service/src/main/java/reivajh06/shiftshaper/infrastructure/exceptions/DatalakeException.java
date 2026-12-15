package reivajh06.shiftshaper.infrastructure.exceptions;

public class DatalakeException extends RuntimeException {

	public DatalakeException(String message) {
		super(message);
	}

	public DatalakeException(String message, Throwable cause) {
		super(message, cause);
	}
}
