package reivajh06.shiftshaper.http;

public interface EndpointOperator<I, O> {

	O run(EndpointContext ctx, I input);
}
