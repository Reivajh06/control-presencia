package reivajh06.shiftshaper.architecture.domain.services;

public class ArgumentsHandlerException extends RuntimeException {
	public ArgumentsHandlerException(String message) {
		super(message);
	}

	public ArgumentsHandlerException(String message, Throwable cause) {
		super(message, cause);
	}
}
