package reivajh06.shiftshaper;

import org.junit.jupiter.api.Test;
import reivajh06.shiftshaper.architecture.domain.services.ArgumentsHandler;
import reivajh06.shiftshaper.architecture.domain.services.ArgumentsHandlerException;

import static org.junit.jupiter.api.Assertions.*;

class ArgumentsHandlerTest {

	private final ArgumentsHandler arguments = new ArgumentsHandler(new String[]{"6363", "temp/management.db", "5672"});

	@Test
	void reads_each_argument_by_position() {
		assertEquals(6363, arguments.argToInt(0));
		assertEquals("temp/management.db", arguments.arg(1));
		assertEquals(5672, arguments.argToInt(2));
	}

	@Test
	void knows_which_positions_are_present() {
		assertTrue(arguments.argsPresentAt(2));
		assertFalse(arguments.argsPresentAt(3));
	}

	@Test
	void a_missing_argument_is_an_error_naming_its_position() {
		ArgumentsHandler none = new ArgumentsHandler(new String[]{});

		ArgumentsHandlerException e = assertThrows(ArgumentsHandlerException.class, () -> none.argToInt(0));
		assertTrue(e.getMessage().contains("position 1"), e.getMessage());
		assertThrows(ArgumentsHandlerException.class, () -> arguments.arg(3));
	}

	@Test
	void a_port_that_is_not_a_number_is_an_error() {
		ArgumentsHandler wrong = new ArgumentsHandler(new String[]{"temp/management.db"});

		ArgumentsHandlerException e = assertThrows(ArgumentsHandlerException.class, () -> wrong.argToInt(0));
		assertInstanceOf(NumberFormatException.class, e.getCause());
	}
}
