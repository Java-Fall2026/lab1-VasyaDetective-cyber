package ua.library.server;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.library.exception.DuplicateIdentityException;

import java.io.IOException;
import java.util.List;

public class ErrorHandlingFilter implements Filter {
    private static final Logger log = LoggerFactory.getLogger(ErrorHandlingFilter.class);

    private final JsonSupport json;

    public ErrorHandlingFilter(JsonSupport json) {
        this.json = json;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        try {
            chain.doFilter(request, response);
        } catch (Throwable throwable) {
            HttpServletRequest httpRequest = (HttpServletRequest) request;
            HttpServletResponse httpResponse = (HttpServletResponse) response;
            ApiError error = toApiError(unwrap(throwable), httpRequest);
            if (httpResponse.isCommitted()) {
                log.error("Response already committed for {} {}", httpRequest.getMethod(), error.path(), throwable);
                return;
            }
            httpResponse.resetBuffer();
            json.write(httpResponse, error.status(), error);
        }
    }

    private ApiError toApiError(Throwable cause, HttpServletRequest request) {
        String path = request.getRequestURI();
        if (cause instanceof HttpException httpException) {
            return new ApiError(httpException.status(), reasonPhrase(httpException.status()),
                    httpException.getMessage(), path, httpException.violations());
        }
        if (cause instanceof JsonProcessingException) {
            return new ApiError(400, reasonPhrase(400),
                    "Тіло запиту містить некоректний JSON або JSON іншого типу", path, List.of());
        }
        if (cause instanceof DuplicateIdentityException) {
            return new ApiError(409, reasonPhrase(409),
                    "Об'єкт із таким ідентифікатором уже існує", path, List.of());
        }
        log.error("Unexpected error while handling {} {}", request.getMethod(), path, cause);
        return new ApiError(500, reasonPhrase(500), "Внутрішня помилка сервера", path, List.of());
    }

    private static Throwable unwrap(Throwable throwable) {
        Throwable current = throwable;
        while (current instanceof ServletException && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    private static String reasonPhrase(int status) {
        return switch (status) {
            case 400 -> "Bad Request";
            case 404 -> "Not Found";
            case 405 -> "Method Not Allowed";
            case 409 -> "Conflict";
            case 415 -> "Unsupported Media Type";
            case 500 -> "Internal Server Error";
            default -> "Error";
        };
    }
}