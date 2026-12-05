package ua.library.storage;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class FileStorage<T> {
    private final Class<T> type;

    public FileStorage(Class<T> type) {
        if (type == null) {
            throw new IllegalArgumentException("Stored type must not be null");
        }
        this.type = type;
    }

    public List<T> load(Path file) throws IOException {
        ObjectMapper mapper = ObjectMapperFactory.forFile(file);
        return mapper.readValue(file.toFile(), mapper.getTypeFactory().constructCollectionType(List.class, type));
    }

    public void save(Path file, List<T> items) throws IOException {
        if (items == null) {
            throw new IllegalArgumentException("Items must not be null");
        }
        Files.createDirectories(file.toAbsolutePath().getParent());
        ObjectMapperFactory.forFile(file).writeValue(file.toFile(), items);
    }
}