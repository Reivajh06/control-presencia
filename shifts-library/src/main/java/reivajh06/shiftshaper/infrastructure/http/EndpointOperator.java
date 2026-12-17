package reivajh06.shiftshaper.infrastructure.http;

public interface EndpointOperator<I, O> {

	O run(EndpointContext ctx, I input);

	I parseInput(String body);

	default HttpStatus successCode() {
		return HttpStatus.OK;
	}
}
