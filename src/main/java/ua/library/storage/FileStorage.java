package ua.library.storage;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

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
        ObjectMapper mapper = mapper(file);
        return mapper.readValue(file.toFile(), mapper.getTypeFactory().constructCollectionType(List.class, type));
    }

    public void save(Path file, List<T> items) throws IOException {
        if (items == null) {
            throw new IllegalArgumentException("Items must not be null");
        }
        Files.createDirectories(file.toAbsolutePath().getParent());
        mapper(file).writeValue(file.toFile(), items);
    }

    private ObjectMapper mapper(Path file) {
        ObjectMapper mapper = DataFormat.fromPath(file) == DataFormat.YAML
                ? new ObjectMapper(new YAMLFactory())
                : new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        return mapper;
    }
}
