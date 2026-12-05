package ua.library;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.library.exception.InvalidDataException;
import ua.library.model.Author;
import ua.library.model.Book;
import ua.library.model.BookLoan;
import ua.library.model.Genre;
import ua.library.model.LoanStatus;
import ua.library.model.Reader;
import ua.library.util.CsvLoader;
import ua.library.util.LibraryUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Tests for Library Domain and Utilities")
class LibraryTest {

    @Test
    @DisplayName("Should correctly create Author object with valid data")
    void testValidObjectCreation() {
        Author author = Author.of("AUTH-001", "Ivan", 1990);
        assertNotNull(author);
        assertEquals("Ivan", author.getName());
    }

    @Test
    @DisplayName("Should report a violation for a blank Author name instead of throwing")
    void testBlankAuthorNameIsReportedByValidator() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        Author author = Author.of("AUTH-001", "", 1990);
        var violations = validator.validate(author);
        assertEquals(1, violations.size());
        assertEquals("name", violations.iterator().next().getPropertyPath().toString());
    }

    @Test
    @DisplayName("Should accurately calculate loan duration in days")
    void testLoanDaysCalculation() {
        Author author = Author.of("AUTH-001", "Ivan", 1990);
        Book book = new Book("978-966-123-456-7", "Book", author, Genre.FICTION, 2000);
        Reader reader = new Reader("TKT-001", "Ivan Franko", LocalDate.of(2005, 5, 15));
        BookLoan loan = new BookLoan(book, reader, LocalDate.now().minusDays(10), LocalDate.now().plusDays(5), null, LoanStatus.ACTIVE);

        assertEquals(15, LibraryUtils.loanDays(loan));
    }

    @Test
    @DisplayName("Should accurately calculate overdue days for a returned book")
    void testOverdueDaysCalculation() {
        Author author = Author.of("AUTH-001", "Ivan", 1990);
        Book book = new Book("978-966-123-456-7", "Book", author, Genre.FICTION, 2000);
        Reader reader = new Reader("TKT-001", "Ivan Franko", LocalDate.of(2005, 5, 15));
        BookLoan loan = new BookLoan(book, reader, LocalDate.now().minusDays(10), LocalDate.now().minusDays(5), LocalDate.now().minusDays(2), LoanStatus.OVERDUE);

        assertEquals(3, LibraryUtils.overdueDays(loan));
    }

    @Test
    @DisplayName("Should load valid rows and skip invalid data gracefully")
    void testCsvLoaderWithValidAndInvalidRows(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("test.csv");
        Files.writeString(file, "code,name,year\nAUTH-001,Valid Name,1990\nAUTH-002,,1990\nAUTH-003,Invalid Year,1000");

        List<Author> authors = CsvLoader.loadAuthors(file.toString());
        assertEquals(1, authors.size());
        assertEquals("Valid Name", authors.get(0).getName());
    }

    @Test
    @DisplayName("Should preserve correct message and cause in InvalidDataException")
    void testInvalidDataExceptionMessageAndCause() {
        Throwable cause = new IllegalArgumentException("Bad year");
        InvalidDataException e = new InvalidDataException("Row 2: error", cause);
        assertEquals("Row 2: error", e.getMessage());
        assertEquals(cause, e.getCause());
    }
}