package ua.library;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.library.model.Author;
import ua.library.model.Book;
import ua.library.model.Genre;
import ua.library.repository.BookRepository;
import ua.library.repository.ReaderRepository;
import ua.library.server.ApiServer;
import ua.library.storage.ObjectMapperFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("REST API over a real server on a random port")
class ApiServerTest {
    private static final String ISBN_1 = "978-966-123-456-7";
    private static final String ISBN_2 = "978-966-222-333-4";
    private static final String ISBN_3 = "978-966-555-666-7";
    private static final ObjectMapper JSON = ObjectMapperFactory.json();

    private BookRepository books;
    private ReaderRepository readers;
    private ApiServer server;
    private HttpClient client;
    private String base;

    @BeforeEach
    void startServer() throws Exception {
        books = new BookRepository();
        readers = new ReaderRepository();
        server = new ApiServer(0, books, readers);
        server.start();
        client = HttpClient.newHttpClient();
        base = "http://localhost:" + server.port();
    }

    @AfterEach
    void stopServer() throws Exception {
        server.stop();
    }

    @Test
    @DisplayName("GET collection returns a JSON array with UTF-8 content type")
    void collectionReturnsJsonArray() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        HttpResponse<String> response = get("/api/books");
        assertEquals(200, response.statusCode());
        String contentType = response.headers().firstValue("Content-Type").orElseThrow().toLowerCase();
        assertTrue(contentType.contains("application/json"));
        assertTrue(contentType.contains("charset=utf-8"));
        assertEquals(1, parse(response.body()).size());
    }

    @Test
    @DisplayName("GET by identity returns 200 for an existing book")
    void getExistingItem() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        HttpResponse<String> response = get("/api/books/" + ISBN_1);
        assertEquals(200, response.statusCode());
        assertEquals("Kobzar", parse(response.body()).get("title").asText());
    }

    @Test
    @DisplayName("GET by identity returns 404 with an ApiError for a missing book")
    void getMissingItemReturns404() throws Exception {
        HttpResponse<String> response = get("/api/books/" + ISBN_1);
        assertEquals(404, response.statusCode());
        assertEquals(404, parse(response.body()).get("status").asInt());
        assertEquals("Not Found", parse(response.body()).get("error").asText());
    }

    @Test
    @DisplayName("POST valid book returns 201, Location, and GET at Location returns the same book")
    void postValidCreatesBook() throws Exception {
        HttpResponse<String> created = post("/api/books", bookJson(ISBN_1, "Kobzar", 1840));
        assertEquals(201, created.statusCode());
        String location = created.headers().firstValue("Location").orElseThrow();
        assertEquals("/api/books/" + ISBN_1, location);
        HttpResponse<String> fetched = get(location);
        assertEquals(200, fetched.statusCode());
        JsonNode node = parse(fetched.body());
        assertEquals(ISBN_1, node.get("isbn").asText());
        assertEquals("Kobzar", node.get("title").asText());
        assertEquals(1840, node.get("publishedYear").asInt());
        assertEquals("Taras Shevchenko", node.get("author").get("name").asText());
    }

    @Test
    @DisplayName("POST invalid book returns 400 with all violations and leaves the repository unchanged")
    void postInvalidBookReturns400() throws Exception {
        HttpResponse<String> response = post("/api/books", bookJson("bad", "", 1840));
        assertEquals(400, response.statusCode());
        assertEquals(3, violationFields(response.body()).size());
        assertEquals(0, books.size());
    }

    @Test
    @DisplayName("Invalid nested author is reported through @Valid and the custom year annotation")
    void postInvalidAuthorIsReported() throws Exception {
        String body = """
                {"isbn":"978-966-123-456-7","title":"Kobzar",
                 "author":{"authorCode":"AUTH-001","name":"","birthYear":2100},
                 "genre":"FICTION","publishedYear":1840}
                """;
        HttpResponse<String> response = post("/api/books", body);
        assertEquals(400, response.statusCode());
        List<String> fields = violationFields(response.body());
        assertEquals(3, fields.size());
        assertTrue(fields.contains("author.name"));
        assertTrue(fields.contains("author.birthYear"));
        assertTrue(fields.contains("publishedYear"));
        assertTrue(response.body().contains("не може бути у майбутньому"));
        assertEquals(0, books.size());
    }

    @Test
    @DisplayName("POST duplicate identity returns 409 and leaves the repository unchanged")
    void postDuplicateReturns409() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        HttpResponse<String> response = post("/api/books", bookJson(ISBN_1, "Another", 1840));
        assertEquals(409, response.statusCode());
        assertEquals(1, books.size());
    }

    @Test
    @DisplayName("POST malformed JSON returns 400, not 500")
    void postBrokenJsonReturns400() throws Exception {
        HttpResponse<String> response = post("/api/books", "{");
        assertEquals(400, response.statusCode());
    }

    @Test
    @DisplayName("POST with text/plain content type returns 415")
    void postWrongContentTypeReturns415() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(URI.create(base + "/api/books"))
                .header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString(bookJson(ISBN_1, "Kobzar", 1840), StandardCharsets.UTF_8))
                .build());
        assertEquals(415, response.statusCode());
    }

    @Test
    @DisplayName("PUT existing book returns 200 and the change is visible in GET")
    void putExistingUpdatesBook() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        HttpResponse<String> response = put("/api/books/" + ISBN_1, bookJson(ISBN_1, "Changed", 1840));
        assertEquals(200, response.statusCode());
        assertEquals("Changed", parse(get("/api/books/" + ISBN_1).body()).get("title").asText());
    }

    @Test
    @DisplayName("PUT missing book returns 404")
    void putMissingReturns404() throws Exception {
        HttpResponse<String> response = put("/api/books/" + ISBN_1, bookJson(ISBN_1, "Kobzar", 1840));
        assertEquals(404, response.statusCode());
    }

    @Test
    @DisplayName("PUT with an identity that differs from the path returns 400")
    void putIdentityMismatchReturns400() throws Exception {
        books.add(book(ISBN_2, "Zahar Berkut", 1883));
        HttpResponse<String> response = put("/api/books/" + ISBN_2, bookJson(ISBN_1, "Kobzar", 1840));
        assertEquals(400, response.statusCode());
    }

    @Test
    @DisplayName("DELETE returns 204, and a later GET returns 404")
    void deleteThenGetReturns404() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        assertEquals(204, delete("/api/books/" + ISBN_1).statusCode());
        assertEquals(404, get("/api/books/" + ISBN_1).statusCode());
    }

    @Test
    @DisplayName("Unsupported method on the collection returns 405 in ApiError format")
    void unsupportedMethodReturns405() throws Exception {
        HttpResponse<String> response = delete("/api/books");
        assertEquals(405, response.statusCode());
        assertEquals("Method Not Allowed", parse(response.body()).get("error").asText());
    }

    @Test
    @DisplayName("Unknown path returns 404 in ApiError format")
    void unknownPathReturns404() throws Exception {
        HttpResponse<String> response = get("/api/unknown");
        assertEquals(404, response.statusCode());
        assertEquals(404, parse(response.body()).get("status").asInt());
    }

    @Test
    @DisplayName("order=ASC and order=DESC return reversed lists")
    void ascAndDescAreReversed() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        books.add(book(ISBN_2, "Zahar Berkut", 1883));
        List<String> asc = isbns(get("/api/books?sort=isbn&order=ASC").body());
        List<String> desc = isbns(get("/api/books?sort=isbn&order=DESC").body());
        assertEquals(List.of(ISBN_1, ISBN_2), asc);
        assertEquals(List.of(ISBN_2, ISBN_1), desc);
    }

    @Test
    @DisplayName("Unknown sort key returns 400")
    void unknownSortReturns400() throws Exception {
        assertEquals(400, get("/api/books?sort=nope").statusCode());
    }

    @Test
    @DisplayName("Invalid order, limit and offset values return 400")
    void invalidQueryValuesReturn400() throws Exception {
        assertEquals(400, get("/api/books?order=SIDEWAYS").statusCode());
        assertEquals(400, get("/api/books?limit=-5").statusCode());
        assertEquals(400, get("/api/books?limit=abc").statusCode());
        assertEquals(400, get("/api/books?offset=-1").statusCode());
    }

    @Test
    @DisplayName("Year range filter returns only books inside the range")
    void yearRangeFilter() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        books.add(book(ISBN_2, "Zahar Berkut", 1883));
        books.add(book(ISBN_3, "Forest Song", 1911));
        assertEquals(List.of(ISBN_2), isbns(get("/api/books?minYear=1850&maxYear=1900").body()));
    }

    @Test
    @DisplayName("limit and offset return the expected page")
    void pagination() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        books.add(book(ISBN_2, "Zahar Berkut", 1883));
        books.add(book(ISBN_3, "Forest Song", 1911));
        assertEquals(List.of(ISBN_2, ISBN_3), isbns(get("/api/books?sort=isbn&limit=2&offset=1").body()));
    }

    @Test
    @DisplayName("Ukrainian text survives POST and GET unchanged")
    void ukrainianTextRoundTrip() throws Exception {
        post("/api/books", bookJson(ISBN_1, "Кобзар", 1840));
        assertEquals("Кобзар", parse(get("/api/books/" + ISBN_1).body()).get("title").asText());
    }

    @Test
    @DisplayName("Parallel POSTs with one identity produce exactly one 201 and the rest 409")
    void parallelPostsCreateExactlyOne() throws Exception {
        int attempts = 20;
        List<CompletableFuture<HttpResponse<String>>> futures = IntStream.range(0, attempts)
                .mapToObj(i -> client.sendAsync(
                        postRequest("/api/books", bookJson(ISBN_1, "Kobzar", 1840)),
                        HttpResponse.BodyHandlers.ofString()))
                .toList();
        List<Integer> statuses = futures.stream()
                .map(CompletableFuture::join)
                .map(HttpResponse::statusCode)
                .toList();
        assertEquals(1, statuses.stream().filter(status -> status == 201).count());
        assertEquals(attempts - 1, statuses.stream().filter(status -> status == 409).count());
        assertEquals(1, books.size());
    }

    @Test
    @DisplayName("POST reader returns 201 with a reader Location")
    void postReaderCreates() throws Exception {
        String body = """
                {"readerTicketNumber":"TKT-100","fullName":"Olena Koval","birthDate":"1998-08-20"}
                """;
        HttpResponse<String> response = post("/api/readers", body);
        assertEquals(201, response.statusCode());
        assertEquals("/api/readers/TKT-100", response.headers().firstValue("Location").orElseThrow());
        assertEquals(1, readers.size());
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(base + path)).GET().build());
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        return send(postRequest(path, body));
    }

    private HttpRequest postRequest(String path, String body) {
        return HttpRequest.newBuilder(URI.create(base + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
    }

    private HttpResponse<String> put(String path, String body) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(base + path))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build());
    }

    private HttpResponse<String> delete(String path) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(base + path)).DELETE().build());
    }

    private static Book book(String isbn, String title, int year) {
        return new Book(isbn, title, Author.of("AUTH-001", "Taras Shevchenko", 1814), Genre.FICTION, year);
    }

    private static String bookJson(String isbn, String title, int year) {
        return "{\"isbn\":\"" + isbn + "\",\"title\":\"" + title + "\","
                + "\"author\":{\"authorCode\":\"AUTH-001\",\"name\":\"Taras Shevchenko\",\"birthYear\":1814},"
                + "\"genre\":\"FICTION\",\"publishedYear\":" + year + "}";
    }

    private static JsonNode parse(String body) throws Exception {
        return JSON.readTree(body);
    }

    private static List<String> violationFields(String body) throws Exception {
        List<String> fields = new ArrayList<>();
        for (JsonNode node : parse(body).get("violations")) {
            fields.add(node.get("field").asText());
        }
        return fields;
    }

    private static List<String> isbns(String body) throws Exception {
        List<String> result = new ArrayList<>();
        for (JsonNode node : parse(body)) {
            result.add(node.get("isbn").asText());
        }
        return result;
    }
}