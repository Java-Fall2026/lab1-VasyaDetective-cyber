package ua.library.storage;

import java.nio.file.Path;
import java.util.Locale;

public enum DataFormat {
    JSON, YAML;

    public static DataFormat fromPath(Path path) {
        if (path == null || path.getFileName() == null) {
            throw new IllegalArgumentException("File path must not be null");
        }
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".json")) {
            return JSON;
        }
        if (name.endsWith(".yaml") || name.endsWith(".yml")) {
            return YAML;
        }
        throw new IllegalArgumentException("Unsupported data file extension: " + name);
    }
}
