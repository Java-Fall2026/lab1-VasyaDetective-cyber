package ua.library.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ua.library.validation.ValidBookPublication;

import java.util.Objects;

@ValidBookPublication
public record Book(
        @NotBlank(message = "ISBN не може бути порожнім")
        @Pattern(regexp = "[0-9X-]{10,17}", message = "ISBN має містити від 10 до 17 допустимих символів")
        String isbn,
        @NotBlank(message = "Назва книги не може бути порожньою")
        @Size(min = 2, max = 150, message = "Назва книги має містити від 2 до 150 символів")
        String title,
        @Valid
        @NotNull(message = "Автор не може бути null")
        Author author,
        @NotNull(message = "Жанр не може бути null")
        Genre genre,
        @Min(value = 1800, message = "Рік публікації має бути не менше 1800")
        int publishedYear)
        implements Comparable<Book> {

    public Book {
    }

    @Override
    public int compareTo(Book other) {
        return isbn.compareTo(other.isbn);
    }

    @Override
    public boolean equals(Object object) {
        return object instanceof Book other && isbn.equals(other.isbn);
    }

    @Override
    public int hashCode() {
        return Objects.hash(isbn);
    }
}