package reivajh06.shiftshaper.http;

import reivajh06.shiftshaper.JsonHandler;

import java.util.Map;
import java.util.logging.Logger;

public class EndpointHandler<I, O> {

	public static <I, O> EndpointHandler<I, O> of(EndpointOperator<I, O> operator, Class<I> inputType) {
		return new EndpointHandler<>(operator, inputType);
	}

	public static <I, O> EndpointHandler<I, O> of(EndpointOperator<I, O> operator) {
		return new EndpointHandler<>(operator);
	}

	private final EndpointOperator<I, O> operator;
	private final Logger logger;
	private final Class<I> inputType;

	private EndpointHandler(EndpointOperator<I, O> operator, Class<I> inputType) {
		this.operator = operator;
		this.inputType = inputType;
		logger = Logger.getLogger(getClass().getName());
	}

	private EndpointHandler(EndpointOperator<I, O> operator) {
		this(operator, (Class<I>) Void.class);
	}

	public void handle(EndpointContext ctx) {
		try {
			I input = parseBody(ctx.body());
			O output = operator.run(ctx, input);

			if(output == null) return;

			ctx.setStatus(HttpStatus.OK)
					.sendResponse(JsonHandler.serialize(output));

			logger.info("Request processed for operator %s ended successfully with error code %s sending DTO %s\n".formatted(
					operator.getClass().getName(),
					HttpStatus.OK,
					output.getClass().getName()
			));

		} catch(EndpointException e) {
			ctx.setStatus(e.errorCode())
					.sendResponse(JsonHandler.serialize(Map.of(
							"error", e.errorCode().name(),
							"message",  e.getMessage()
					)));

			logger.warning("Request processed for operator %s failed with error code %s. Error message: %s\n".formatted(
					operator.getClass().getName(),
					e.errorCode(),
					e.getMessage()
			));

		} catch(Exception e) {
			ctx.setStatus(HttpStatus.INTERNAL_SERVER_ERROR)
					.sendResponse(JsonHandler.serialize(Map.of(
							"error", HttpStatus.INTERNAL_SERVER_ERROR.name(),
							"message",  "Unexpected exception occurred while processing request"
					)));

			logger.severe("Request processed for operator %s failed by an internal error %s. Error message: %s\n".formatted(
					operator.getClass().getName(),
					HttpStatus.INTERNAL_SERVER_ERROR,
					e.getMessage()
			));
		}
	}

	private I parseBody(String body) {
		if(inputType == Void.class) return null;

		I input;
		try {
			input = JsonHandler.deserialize(body, inputType);
		} catch(Exception e) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Request body is not valid JSON", e);
		}

		if(input == null) throw new EndpointException(HttpStatus.BAD_REQUEST, "Request body is required");
		return input;
	}
}

