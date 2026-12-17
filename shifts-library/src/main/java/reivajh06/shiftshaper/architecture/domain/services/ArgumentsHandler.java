package reivajh06.shiftshaper.architecture.domain.services;

public class ArgumentsHandler {

	private final String[] args;

	public ArgumentsHandler(String[] args) {
		this.args = args;
	}

	public boolean argsPresentAt(int index) {
		return args.length > index;
	}

	public String arg(int index) {
		if(args.length <= index) {
			throw new ArgumentsHandlerException("Error while trying to obtain argument at position %s with %s arguments".formatted(index + 1, args.length));
		}

		return args[index];
	}

	public int argToInt(int index) {
		String arg = arg(index);

		try {
			return Integer.parseInt(arg);

		} catch(NumberFormatException e) {
			throw new ArgumentsHandlerException("Error while parsing argument %s".formatted(arg), e);
		}
	}
}
