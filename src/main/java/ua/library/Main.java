package ua.library;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.library.config.AppProperties;
import ua.library.loader.DataLoader;
import ua.library.loader.LoadResult;
import ua.library.loader.RejectedRecord;
import ua.library.model.Book;
import ua.library.model.Reader;
import ua.library.repository.BookRepository;
import ua.library.repository.ReaderRepository;
import ua.library.server.ApiServer;
import ua.library.storage.FileStorage;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;

public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws Exception {
        AppProperties properties = new AppProperties();
        int port = Integer.parseInt(properties.required("server.port"));
        Path readersFile = Path.of(properties.required("readers.data.path"));
        Path booksFile = Path.of(properties.required("books.data.path"));
        Path savedReadersFile = Path.of(properties.required("saved.readers.path"));
        Path savedBooksFile = Path.of(properties.required("saved.books.path"));

        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        ReaderRepository readers = new ReaderRepository();
        BookRepository books = new BookRepository();

        printResult("читачів", new DataLoader<>(new FileStorage<>(Reader.class), readers, validator)
                .load(readersFile));
        printResult("книг", new DataLoader<>(new FileStorage<>(Book.class), books, validator)
                .load(booksFile));

        ApiServer server = new ApiServer(port, books, readers);
        server.start();

        Runtime.getRuntime().addShutdownHook(new Thread(
                () -> shutdown(server, books, readers, savedBooksFile, savedReadersFile),
                "shutdown"));

        System.out.println("Сервер запущено: http://localhost:" + server.port() + "/api/books");
        System.out.println("Для зупинки натисніть Ctrl+C; стан буде збережено у "
                + savedBooksFile + " і " + savedReadersFile);
        new CountDownLatch(1).await();
    }

    private static void shutdown(ApiServer server, BookRepository books, ReaderRepository readers,
                                 Path savedBooksFile, Path savedReadersFile) {
        try {
            server.stop();
        } catch (Exception exception) {
            log.error("Failed to stop the server", exception);
        }
        try {
            new FileStorage<>(Book.class).save(savedBooksFile, books.findAll());
            new FileStorage<>(Reader.class).save(savedReadersFile, readers.findAll());
            System.out.println("Збережено книг: " + books.size() + ", читачів: " + readers.size());
        } catch (IOException exception) {
            log.error("Failed to save repository state", exception);
        }
    }

    private static void printResult(String name, LoadResult result) {
        System.out.println("Завантаження " + name + ": прочитано " + result.read()
                + ", додано " + result.added() + ", відкинуто " + result.rejected().size());
        for (RejectedRecord rejected : result.rejected()) {
            System.out.println("Відкинуто запис " + rejected.recordNumber() + ": " + rejected.violations());
        }
    }
}