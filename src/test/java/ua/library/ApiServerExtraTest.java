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
import ua.library.model.Reader;
import ua.library.repository.BookRepository;
import ua.library.repository.ReaderRepository;
import ua.library.server.ApiServer;
import ua.library.storage.ObjectMapperFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Additional REST API scenarios: validation, deletion, readers, query parameters")
class ApiServerExtraTest {
    private static final String ISBN_1 = "978-966-123-456-7";
    private static final String ISBN_2 = "978-966-222-333-4";
    private static final String TICKET_1 = "TKT-001";
    private static final String TICKET_2 = "TKT-002";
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
    @DisplayName("Second DELETE of the same book returns 404 in ApiError format")
    void secondDeleteReturns404() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        assertEquals(204, delete("/api/books/" + ISBN_1).statusCode());
        HttpResponse<String> second = delete("/api/books/" + ISBN_1);
        assertEquals(404, second.statusCode());
        assertEquals("Not Found", parse(second.body()).get("error").asText());
    }

    @Test
    @DisplayName("PUT with an invalid body returns 400 and the stored book stays unchanged")
    void putInvalidBodyKeepsOldBook() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        HttpResponse<String> response = put("/api/books/" + ISBN_1, bookJson(ISBN_1, "", 1840));
        assertEquals(400, response.statusCode());
        assertTrue(violationFields(response.body()).contains("title"));
        assertEquals("Kobzar", parse(get("/api/books/" + ISBN_1).body()).get("title").asText());
    }

    @Test
    @DisplayName("PUT with text/plain content type returns 415 and the stored book stays unchanged")
    void putWrongContentTypeReturns415() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        HttpResponse<String> response = send(HttpRequest.newBuilder(URI.create(base + "/api/books/" + ISBN_1))
                .header("Content-Type", "text/plain")
                .PUT(HttpRequest.BodyPublishers.ofString(bookJson(ISBN_1, "Changed", 1840), StandardCharsets.UTF_8))
                .build());
        assertEquals(415, response.statusCode());
        assertEquals("Kobzar", parse(get("/api/books/" + ISBN_1).body()).get("title").asText());
    }

    @Test
    @DisplayName("Malformed JSON on POST does not add anything to the repository")
    void malformedJsonLeavesRepositoryUnchanged() throws Exception {
        HttpResponse<String> response = post("/api/books", "{");
        assertEquals(400, response.statusCode());
        assertEquals(0, books.size());
    }

    @Test
    @DisplayName("POST to an item path returns 405 in ApiError format")
    void postToItemPathReturns405() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        HttpResponse<String> response = post("/api/books/" + ISBN_1, bookJson(ISBN_1, "Kobzar", 1840));
        assertEquals(405, response.statusCode());
        assertEquals("Method Not Allowed", parse(response.body()).get("error").asText());
    }

    @Test
    @DisplayName("Extra path segment after an identity returns 404 in ApiError format")
    void extraSegmentReturns404() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        HttpResponse<String> response = get("/api/books/" + ISBN_1 + "/extra");
        assertEquals(404, response.statusCode());
        assertEquals(404, parse(response.body()).get("status").asInt());
    }

    @Test
    @DisplayName("POST invalid reader returns 400 with violations and the repository stays empty")
    void postInvalidReaderReturns400() throws Exception {
        HttpResponse<String> response = post("/api/readers", readerJson("bad", "", "2099-01-01"));
        assertEquals(400, response.statusCode());
        List<String> fields = violationFields(response.body());
        assertTrue(fields.contains("readerTicketNumber"));
        assertTrue(fields.contains("fullName"));
        assertTrue(fields.contains("birthDate"));
        assertEquals(0, readers.size());
    }

    @Test
    @DisplayName("POST duplicate reader returns 409 and the repository size does not change")
    void postDuplicateReaderReturns409() throws Exception {
        readers.add(reader(TICKET_1, "Ivan Franko", LocalDate.of(2005, 5, 15)));
        HttpResponse<String> response = post("/api/readers", readerJson(TICKET_1, "Other", "2000-01-01"));
        assertEquals(409, response.statusCode());
        assertEquals(1, readers.size());
    }

    @Test
    @DisplayName("GET reader by ticket returns 200 for an existing reader and 404 for a missing one")
    void getReaderByTicket() throws Exception {
        readers.add(reader(TICKET_1, "Ivan Franko", LocalDate.of(2005, 5, 15)));
        HttpResponse<String> found = get("/api/readers/" + TICKET_1);
        assertEquals(200, found.statusCode());
        assertEquals("Ivan Franko", parse(found.body()).get("fullName").asText());
        assertEquals(404, get("/api/readers/" + TICKET_2).statusCode());
    }

    @Test
    @DisplayName("PUT existing reader returns 200 and the change is visible in GET")
    void putExistingReaderUpdates() throws Exception {
        readers.add(reader(TICKET_1, "Ivan Franko", LocalDate.of(2005, 5, 15)));
        HttpResponse<String> response = put("/api/readers/" + TICKET_1,
                readerJson(TICKET_1, "Ivan Updated", "2005-05-15"));
        assertEquals(200, response.statusCode());
        assertEquals("Ivan Updated", parse(get("/api/readers/" + TICKET_1).body()).get("fullName").asText());
    }

    @Test
    @DisplayName("PUT reader with a ticket that differs from the path returns 400")
    void putReaderIdentityMismatchReturns400() throws Exception {
        readers.add(reader(TICKET_1, "Ivan Franko", LocalDate.of(2005, 5, 15)));
        HttpResponse<String> response = put("/api/readers/" + TICKET_1,
                readerJson(TICKET_2, "Ivan Franko", "2005-05-15"));
        assertEquals(400, response.statusCode());
        assertTrue(readers.findByIdentity(TICKET_1).isPresent());
    }

    @Test
    @DisplayName("DELETE reader returns 204, and a later GET returns 404")
    void deleteReaderThenGetReturns404() throws Exception {
        readers.add(reader(TICKET_1, "Ivan Franko", LocalDate.of(2005, 5, 15)));
        assertEquals(204, delete("/api/readers/" + TICKET_1).statusCode());
        assertEquals(404, get("/api/readers/" + TICKET_1).statusCode());
    }

    @Test
    @DisplayName("Reader name filter returns only matching readers")
    void readerNameFilter() throws Exception {
        readers.add(reader(TICKET_1, "Ivan Franko", LocalDate.of(2005, 5, 15)));
        readers.add(reader(TICKET_2, "Olena Koval", LocalDate.of(1998, 8, 20)));
        List<String> tickets = tickets(get("/api/readers?name=Ivan").body());
        assertEquals(List.of(TICKET_1), tickets);
    }

    @Test
    @DisplayName("Combined title and year filters with sort, order and limit return the expected book")
    void combinedFiltersReturnExpectedBook() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        books.add(book(ISBN_2, "Zahar Berkut", 1883));
        List<String> isbns = isbns(get("/api/books?title=a&minYear=1800&maxYear=1850&sort=year&order=DESC&limit=1").body());
        assertEquals(List.of(ISBN_1), isbns);
    }

    @Test
    @DisplayName("Unknown query parameter returns 400")
    void unknownQueryParameterReturns400() throws Exception {
        assertEquals(400, get("/api/books?foo=1").statusCode());
    }

    @Test
    @DisplayName("Repeated query parameter returns 400")
    void repeatedQueryParameterReturns400() throws Exception {
        assertEquals(400, get("/api/books?sort=isbn&sort=title").statusCode());
    }

    @Test
    @DisplayName("Empty query parameter value returns 400")
    void emptyQueryParameterReturns400() throws Exception {
        assertEquals(400, get("/api/books?sort=").statusCode());
    }

    @Test
    @DisplayName("Stats endpoint returns a JSON object with counts per genre")
    void statsEndpointReturnsCounts() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        books.add(book(ISBN_2, "Zahar Berkut", 1883));
        HttpResponse<String> response = get("/api/books/stats");
        assertEquals(200, response.statusCode());
        assertEquals(2, parse(response.body()).get("FICTION").asLong());
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(base + path)).GET().build());
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(base + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build());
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

    private static Reader reader(String ticket, String name, LocalDate birthDate) {
        return new Reader(ticket, name, birthDate);
    }

    private static String bookJson(String isbn, String title, int year) {
        return "{\"isbn\":\"" + isbn + "\",\"title\":\"" + title + "\","
                + "\"author\":{\"authorCode\":\"AUTH-001\",\"name\":\"Taras Shevchenko\",\"birthYear\":1814},"
                + "\"genre\":\"FICTION\",\"publishedYear\":" + year + "}";
    }

    private static String readerJson(String ticket, String name, String birthDate) {
        return "{\"readerTicketNumber\":\"" + ticket + "\",\"fullName\":\"" + name + "\","
                + "\"birthDate\":\"" + birthDate + "\"}";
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

    private static List<String> tickets(String body) throws Exception {
        List<String> result = new ArrayList<>();
        for (JsonNode node : parse(body)) {
            result.add(node.get("readerTicketNumber").asText());
        }
        return result;
    }
        @Test
    @DisplayName("Filtered list keeps the requested sort order")
    void filteredListKeepsSortOrder() throws Exception {
        books.add(book(ISBN_1, "Kobzar", 1840));
        books.add(book(ISBN_2, "Zahar Berkut", 1883));
        books.add(book("978-966-555-666-7", "Forest Song", 1911));
        assertEquals(List.of("978-966-555-666-7", ISBN_2, ISBN_1),
                isbns(get("/api/books?minYear=1800&sort=isbn&order=DESC").body()));
    }

    @Test
    @DisplayName("POST to the stats endpoint returns 405")
    void postToStatsReturns405() throws Exception {
        assertEquals(405, post("/api/books/stats", "{}").statusCode());
    }
}
