package ua.library.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class AppProperties {
    private final Properties properties = new Properties();

    public AppProperties() throws IOException {
        try (InputStream input = AppProperties.class.getClassLoader().getResourceAsStream("app.properties")) {
            if (input == null) {
                throw new IOException("Resource app.properties was not found");
            }
            properties.load(input);
        }
    }

    public String required(String key) {
        return required(properties, key);
    }

    public static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required property is missing: " + key);
        }
        return value.trim();
    }
}
