package ua.library.server;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ua.library.model.Book;
import ua.library.repository.BookRepository;

import java.io.IOException;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class BookServlet extends HttpServlet {
    private static final Set<String> PARAMS =
            Set.of("title", "minYear", "maxYear", "sort", "order", "limit", "offset");

    private static final Map<String, Comparator<Book>> SORT_KEYS = Map.of(
            "isbn", Comparator.comparing(Book::isbn),
            "title", Comparator.comparing(Book::title),
            "year", Comparator.comparingInt(Book::publishedYear));

    private final BookRepository books;
    private final JsonSupport json;

    public BookServlet(BookRepository books, JsonSupport json) {
        this.books = books;
        this.json = json;
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getPathInfo();
        String method = request.getMethod();

        if ("/stats".equals(path)) {
            if (!"GET".equals(method)) {
                throw HttpException.methodNotAllowed("Метод " + method + " не підтримується для цього шляху");
            }
            json.write(response, 200, books.countByGenre());
            return;
        }

        PathRoute route = PathRoute.parse(path);
        switch (route.kind()) {
            case UNKNOWN -> throw HttpException.notFound("Шлях не знайдено");
            case COLLECTION -> {
                switch (method) {
                    case "GET" -> list(request, response);
                    case "POST" -> create(request, response);
                    default -> throw HttpException.methodNotAllowed(
                            "Метод " + method + " не підтримується для цього шляху");
                }
            }
            case ITEM -> {
                switch (method) {
                    case "GET" -> getItem(route.id(), response);
                    case "PUT" -> replace(route.id(), request, response);
                    case "DELETE" -> delete(route.id(), response);
                    default -> throw HttpException.methodNotAllowed(
                            "Метод " + method + " не підтримується для цього шляху");
                }
            }
        }
    }

    private void list(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Map<String, String> params = QueryParams.parse(request, PARAMS);
        ListQuery query = ListQuery.from(params, SORT_KEYS.keySet());
        Comparator<Book> comparator = query.comparator(SORT_KEYS, books::identityOf);
        List<Book> sorted = books.findAllSorted(comparator);

        String title = params.get("title");
        int[] range = QueryParams.yearRange(params);
        if (title != null || range != null) {
            Set<String> allowed = null;
            if (title != null) {
                allowed = isbnsOf(books.findByTitle(title));
            }
            if (range != null) {
                Set<String> byYear = isbnsOf(books.findByPublishedYearBetween(range[0], range[1]));
                if (allowed == null) {
                    allowed = byYear;
                } else {
                    allowed.retainAll(byYear);
                }
            }
            Set<String> keep = allowed;
            sorted = sorted.stream().filter(book -> keep.contains(book.isbn())).toList();
        }
        json.write(response, 200, query.page(sorted));
    }

    private static Set<String> isbnsOf(List<Book> items) {
        return items.stream().map(Book::isbn).collect(Collectors.toCollection(HashSet::new));
    }

    private void getItem(String isbn, HttpServletResponse response) throws IOException {
        Book book = books.findByIdentity(isbn)
                .orElseThrow(() -> HttpException.notFound("Книгу з ISBN " + isbn + " не знайдено"));
        json.write(response, 200, book);
    }

    private void create(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Book book = json.readValid(request, Book.class);
        books.add(book);
        response.setHeader("Location", "/api/books/" + PathRoute.encodeSegment(books.identityOf(book)));
        json.write(response, 201, book);
    }

    private void replace(String isbn, HttpServletRequest request, HttpServletResponse response) throws IOException {
        Book book = json.readValid(request, Book.class);
        if (!books.identityOf(book).equals(isbn)) {
            throw HttpException.badRequest(
                    "ISBN у тілі не збігається з ISBN у шляху; змінити ідентифікатор через PUT не можна");
        }
        if (!books.replace(book)) {
            throw HttpException.notFound("Книгу з ISBN " + isbn + " не знайдено");
        }
        json.write(response, 200, book);
    }

    private void delete(String isbn, HttpServletResponse response) {
        if (!books.removeByIdentity(isbn)) {
            throw HttpException.notFound("Книгу з ISBN " + isbn + " не знайдено");
        }
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }
}