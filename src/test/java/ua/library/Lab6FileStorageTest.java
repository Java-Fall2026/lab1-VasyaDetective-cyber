package ua.library;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.library.config.AppProperties;
import ua.library.loader.DataLoader;
import ua.library.loader.LoadResult;
import ua.library.model.Author;
import ua.library.model.Book;
import ua.library.model.Genre;
import ua.library.model.Reader;
import ua.library.repository.BookRepository;
import ua.library.repository.ReaderRepository;
import ua.library.storage.DataFormat;
import ua.library.storage.FileStorage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Lab 6 file storage and validation tests")
class Lab6FileStorageTest {
    @TempDir
    Path tempDir;

    private static Validator validator;
    private final Author author = Author.of("AUTH-001", "Test Author", 1970);

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("JSON save and load should preserve readers")
    void jsonRoundTrip() throws IOException {
        List<Reader> expected = List.of(reader("TKT-001", "First Reader", 2000));
        Path file = tempDir.resolve("readers.json");
        FileStorage<Reader> storage = new FileStorage<>(Reader.class);
        storage.save(file, expected);
        assertEquals(expected, storage.load(file));
    }

    @Test
    @DisplayName("YAML save and load should preserve books")
    void yamlRoundTrip() throws IOException {
        List<Book> expected = List.of(book("978-000-000-000-1", "First Book", 2000));
        Path file = tempDir.resolve("books.yaml");
        FileStorage<Book> storage = new FileStorage<>(Book.class);
        storage.save(file, expected);
        assertEquals(expected, storage.load(file));
    }

    @Test
    @DisplayName("Dates should be stored as ISO strings")
    void dateIsStoredAsIsoString() throws IOException {
        Path file = tempDir.resolve("readers.json");
        new FileStorage<Reader>(Reader.class).save(file, List.of(reader("TKT-001", "Reader", 2000)));
        String content = Files.readString(file);
        assertTrue(content.contains("2000-01-01"));
        assertFalse(content.contains("[2000"));
    }

    @Test
    @DisplayName("Unknown extension should be rejected")
    void unknownExtensionIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> DataFormat.fromPath(Path.of("data.txt")));
    }

    @Test
    @DisplayName("Standard validation annotations should report expected fields")
    void standardValidationReportsFields() {
        Reader invalid = new Reader("bad", "", LocalDate.now().plusDays(1));
        var paths = validator.validate(invalid).stream().map(v -> v.getPropertyPath().toString()).toList();
        assertTrue(paths.contains("readerTicketNumber"));
        assertTrue(paths.contains("fullName"));
        assertTrue(paths.contains("birthDate"));
    }

    @Test
    @DisplayName("Standard book annotations should report every invalid field")
    void standardBookValidationReportsFields() {
        Book invalid = new Book("bad", "", null, null, 1700);
        var paths = validator.validate(invalid).stream().map(v -> v.getPropertyPath().toString()).toList();
        assertTrue(paths.contains("isbn"));
        assertTrue(paths.contains("title"));
        assertTrue(paths.contains("author"));
        assertTrue(paths.contains("genre"));
        assertTrue(paths.contains("publishedYear"));
    }

    @Test
    @DisplayName("Valid custom cross-field object should pass")
    void validCustomConstraintPasses() {
        assertTrue(validator.validate(book("978-000-000-000-1", "Valid", 2000)).isEmpty());
    }

    @Test
    @DisplayName("Invalid custom cross-field object should fail")
    void invalidCustomConstraintFails() {
        Book invalid = book("978-000-000-000-1", "Invalid", 1960);
        assertTrue(validator.validate(invalid).stream()
                .anyMatch(v -> v.getMessage().contains("раніше року народження")));
    }

    @Test
    @DisplayName("DataLoader should keep valid records and reject invalid records")
    void loaderRejectsInvalidRecords() throws IOException {
        Path file = tempDir.resolve("readers.json");
        Files.writeString(file, "[{\"readerTicketNumber\":\"TKT-001\",\"fullName\":\"Valid\",\"birthDate\":\"2000-01-01\"},"
                + "{\"readerTicketNumber\":\"bad\",\"fullName\":\"Invalid\",\"birthDate\":\"2000-01-01\"}]");
        ReaderRepository repository = new ReaderRepository();
        LoadResult result = new DataLoader<>(new FileStorage<>(Reader.class), repository, validator).load(file);
        assertEquals(2, result.read());
        assertEquals(1, result.added());
        assertEquals(1, result.rejected().size());
        assertEquals(1, repository.size());
    }

    @Test
    @DisplayName("Duplicate should be rejected instead of escaping")
    void duplicateIsRejected() throws IOException {
        Path file = tempDir.resolve("readers.json");
        String json = "[{\"readerTicketNumber\":\"TKT-001\",\"fullName\":\"First\",\"birthDate\":\"2000-01-01\"},"
                + "{\"readerTicketNumber\":\"TKT-001\",\"fullName\":\"Second\",\"birthDate\":\"2000-01-01\"}]";
        Files.writeString(file, json);
        LoadResult result = new DataLoader<>(new FileStorage<>(Reader.class), new ReaderRepository(), validator).load(file);
        assertEquals(1, result.rejected().size());
        assertTrue(result.rejected().get(0).violations().get(0).contains("Duplicate identity"));
    }

    @Test
    @DisplayName("Broken and missing files should return rejected results")
    void brokenAndMissingFilesAreRejected() {
        ReaderRepository repository = new ReaderRepository();
        DataLoader<Reader> loader = new DataLoader<>(new FileStorage<>(Reader.class), repository, validator);
        LoadResult broken = loader.load(tempDir.resolve("broken.json"));
        LoadResult missing = loader.load(tempDir.resolve("missing.json"));
        assertEquals(1, broken.rejected().size());
        assertEquals(1, missing.rejected().size());
        assertEquals(0, repository.size());
    }

    @Test
    @DisplayName("Missing property should mention its key")
    void missingPropertyMentionsKey() {
        Properties properties = new Properties();
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> AppProperties.required(properties, "readers.data.path"));
        assertTrue(exception.getMessage().contains("readers.data.path"));
    }

    private Reader reader(String ticket, String name, int year) {
        return new Reader(ticket, name, LocalDate.of(year, 1, 1));
    }

    private Book book(String isbn, String title, int year) {
        return new Book(isbn, title, author, Genre.FICTION, year);
    }
}
