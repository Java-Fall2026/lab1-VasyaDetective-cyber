package ua.library.server;

import java.util.List;

public class HttpException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final int status;
    private final List<ApiError.Violation> violations;

    private HttpException(int status, String message, List<ApiError.Violation> violations) {
        super(message);
        this.status = status;
        this.violations = List.copyOf(violations);
    }

    public static HttpException badRequest(String message) {
        return new HttpException(400, message, List.of());
    }

    public static HttpException validation(List<ApiError.Violation> violations) {
        return new HttpException(400, "Тіло запиту не пройшло валідацію", violations);
    }

    public static HttpException notFound(String message) {
        return new HttpException(404, message, List.of());
    }

    public static HttpException methodNotAllowed(String message) {
        return new HttpException(405, message, List.of());
    }

    public static HttpException unsupportedMediaType(String message) {
        return new HttpException(415, message, List.of());
    }

    public int status() {
        return status;
    }

    public List<ApiError.Violation> violations() {
        return violations;
    }
}