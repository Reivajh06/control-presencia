package reivajh06.shiftshaper.infrastructure.datalake;

import reivajh06.shiftshaper.infrastructure.exceptions.DatalakeException;
import reivajh06.shiftshaper.infrastructure.JsonHandler;
import reivajh06.shiftshaper.architecture.ports.Datalake;
import reivajh06.shiftshaper.architecture.events.Event;
import reivajh06.shiftshaper.architecture.events.EventType;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class JsonDatalake implements Datalake {

	private final String datalakePath;

	public JsonDatalake(String datalakePath) {
		this.datalakePath = datalakePath;
	}

	@Override
	public void publish(Event event) {
		try {
			File eventFolder = new File(datalakePath, event.type().formattedName());
			eventFolder.mkdirs();

			File target = new File(eventFolder, LocalDateTime.parse(event.timestamp()).toLocalDate().toString() + ".jsonl");

			Files.writeString(target.toPath(), JsonHandler.serialize(event) + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);

		} catch (IOException e) {
			throw new DatalakeException("Error while publishing event: %s".formatted(event), e);
		}
	}

	@Override
	public List<Event> readEvents(EventType eventType) {
		File[] files = new File(datalakePath + "/" + eventType.formattedName()).listFiles();

		if(files == null) return new ArrayList<>();

		return Arrays.stream(files)
				.map(File::toPath)
				.map(path -> {
					try {
						return Files.readAllLines(path);
					} catch (IOException e) {
						throw new RuntimeException(e);
					}
				})
				.flatMap(List::stream)
				.map(json -> JsonHandler.deserialize(json, Event.class))
				.toList();
	}
}
