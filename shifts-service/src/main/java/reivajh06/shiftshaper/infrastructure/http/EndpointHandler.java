package reivajh06.shiftshaper.infrastructure.http;

import reivajh06.shiftshaper.infrastructure.JsonHandler;
import reivajh06.shiftshaper.infrastructure.exceptions.EndpointException;

import java.util.Map;
import java.util.logging.Logger;

public class EndpointHandler<I, O> {

	public static <I, O> EndpointHandler<I, O> of(EndpointOperator<I, O> operator) {
		return new EndpointHandler<>(operator);
	}

	private final EndpointOperator<I, O> operator;
	private final Logger logger;

	private EndpointHandler(EndpointOperator<I, O> operator) {
		this.operator = operator;
		logger = Logger.getLogger(getClass().getName());
	}

	public void handle(EndpointContext ctx) {
		try {
			I input = parseInput(ctx);

			O output = operator.run(ctx, input);

			if(output == null) return;

			ctx.setStatus(operator.successCode())
					.sendResponse(JsonHandler.serialize(output));

			logger.info("Request processed for operator %s ended successfully with code %s sending DTO %s\n".formatted(
					operator.getClass().getName(),
					operator.successCode(),
					output.getClass().getName()
			));

		} catch(EndpointException e) {
			reportError(e, ctx, false);

		} catch(Exception e) {
			reportError(e, ctx, true);
		}
	}

	private I parseInput(EndpointContext ctx) {
		I input;

		try {
			input = operator.parseInput(ctx.body());

		} catch (RuntimeException e) {
			throw new EndpointException(HttpStatus.BAD_REQUEST, "Malformed request body");
		}

		return input;
	}

	private void reportError(Exception e, EndpointContext ctx, boolean unexpected) {
		HttpStatus status = unexpected ?
				HttpStatus.INTERNAL_SERVER_ERROR
				: ((EndpointException) e).errorCode();

		ctx.setStatus(status)
				.sendResponse(JsonHandler.serialize(Map.of(
						"error", status.name(),
						"message",  unexpected ? "Unexpected exception occurred while processing request" : e.getMessage()
				)));

		logger.severe("Request processed for operator %s failed by an internal error %s. Error message: %s\n".formatted(
				operator.getClass().getName(),
				status,
				e.getMessage()
		));
	}
}

