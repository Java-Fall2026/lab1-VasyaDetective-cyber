package ua.library.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class JsonSupport {
    private static final String JSON_MEDIA_TYPE = "application/json";

    private final ObjectMapper mapper;
    private final Validator validator;

    public JsonSupport(ObjectMapper mapper, Validator validator) {
        if (mapper == null || validator == null) {
            throw new IllegalArgumentException("Mapper and validator must not be null");
        }
        this.mapper = mapper;
        this.validator = validator;
    }

    public <T> T readValid(HttpServletRequest request, Class<T> type) throws IOException {
        requireJsonContentType(request);
        T value = mapper.readValue(request.getInputStream(), type);
        if (value == null) {
            throw HttpException.badRequest("Тіло запиту порожнє");
        }
        Set<ConstraintViolation<T>> violations = validator.validate(value);
        if (!violations.isEmpty()) {
            throw HttpException.validation(toViolations(violations));
        }
        return value;
    }

    public <T> void write(HttpServletResponse response, int status, T body) throws IOException {
        byte[] bytes = mapper.writeValueAsBytes(body);
        response.setStatus(status);
        response.setContentType("application/json; charset=UTF-8");
        response.setContentLength(bytes.length);
        response.getOutputStream().write(bytes);
    }

    private static void requireJsonContentType(HttpServletRequest request) {
        String contentType = request.getContentType();
        if (contentType == null) {
            throw HttpException.unsupportedMediaType("Очікувався Content-Type application/json");
        }
        String mediaType = contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        if (!JSON_MEDIA_TYPE.equals(mediaType)) {
            throw HttpException.unsupportedMediaType("Очікувався Content-Type application/json");
        }
    }

    private static <T> List<ApiError.Violation> toViolations(Set<ConstraintViolation<T>> violations) {
        return violations.stream()
                .map(v -> new ApiError.Violation(v.getPropertyPath().toString(), v.getMessage()))
                .sorted(Comparator.comparing(ApiError.Violation::field)
                        .thenComparing(ApiError.Violation::message))
                .toList();
    }
}