package ua.library.server;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ua.library.model.Reader;
import ua.library.repository.ReaderRepository;

import java.io.IOException;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class ReaderServlet extends HttpServlet {
    private static final Set<String> PARAMS =
            Set.of("name", "minYear", "maxYear", "sort", "order", "limit", "offset");

    private static final Map<String, Comparator<Reader>> SORT_KEYS = Map.of(
            "ticket", Comparator.comparing(Reader::readerTicketNumber),
            "name", Comparator.comparing(Reader::fullName),
            "birthDate", Comparator.comparing(Reader::birthDate));

    private final ReaderRepository readers;
    private final JsonSupport json;

    public ReaderServlet(ReaderRepository readers, JsonSupport json) {
        this.readers = readers;
        this.json = json;
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response) throws IOException {
        PathRoute route = PathRoute.parse(request.getPathInfo());
        String method = request.getMethod();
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
        Comparator<Reader> comparator = query.comparator(SORT_KEYS, readers::identityOf);
        List<Reader> sorted = readers.findAllSorted(comparator);

        String name = params.get("name");
        int[] range = QueryParams.yearRange(params);
        if (name != null || range != null) {
            Set<String> allowed = null;
            if (name != null) {
                allowed = ticketsOf(readers.findByName(name));
            }
            if (range != null) {
                Set<String> byYear = ticketsOf(readers.findByBirthYearBetween(range[0], range[1]));
                if (allowed == null) {
                    allowed = byYear;
                } else {
                    allowed.retainAll(byYear);
                }
            }
            Set<String> keep = allowed;
            sorted = sorted.stream().filter(reader -> keep.contains(reader.readerTicketNumber())).toList();
        }
        json.write(response, 200, query.page(sorted));
    }

    private static Set<String> ticketsOf(List<Reader> items) {
        return items.stream().map(Reader::readerTicketNumber).collect(Collectors.toCollection(HashSet::new));
    }

    private void getItem(String ticket, HttpServletResponse response) throws IOException {
        Reader reader = readers.findByIdentity(ticket)
                .orElseThrow(() -> HttpException.notFound("Читача з квитком " + ticket + " не знайдено"));
        json.write(response, 200, reader);
    }

    private void create(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Reader reader = json.readValid(request, Reader.class);
        readers.add(reader);
        response.setHeader("Location", "/api/readers/" + PathRoute.encodeSegment(readers.identityOf(reader)));
        json.write(response, 201, reader);
    }

    private void replace(String ticket, HttpServletRequest request, HttpServletResponse response) throws IOException {
        Reader reader = json.readValid(request, Reader.class);
        if (!readers.identityOf(reader).equals(ticket)) {
            throw HttpException.badRequest(
                    "Номер квитка у тілі не збігається з номером у шляху; змінити ідентифікатор через PUT не можна");
        }
        if (!readers.replace(reader)) {
            throw HttpException.notFound("Читача з квитком " + ticket + " не знайдено");
        }
        json.write(response, 200, reader);
    }

    private void delete(String ticket, HttpServletResponse response) {
        if (!readers.removeByIdentity(ticket)) {
            throw HttpException.notFound("Читача з квитком " + ticket + " не знайдено");
        }
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }
}