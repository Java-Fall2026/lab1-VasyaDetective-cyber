package ua.library.model;

import ua.library.util.LibraryUtils;
import java.time.LocalDate;
import java.util.Objects;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

public record Reader(
        @NotBlank(message = "Номер читацького квитка не може бути порожнім")
        @Pattern(regexp = "[A-Z0-9-]{5,10}", message = "Номер читацького квитка має містити 5-10 латинських символів")
        String readerTicketNumber,
        @NotBlank(message = "Ім'я читача не може бути порожнім")
        @Size(min = 3, max = 80, message = "Ім'я читача має містити від 3 до 80 символів")
        String fullName,
        @NotNull(message = "Дата народження не може бути null")
        @Past(message = "Дата народження має бути в минулому")
        LocalDate birthDate)
        implements Comparable<Reader> {
    public Reader {
    }

    @Override
    public int compareTo(Reader other) {
        return readerTicketNumber.compareTo(other.readerTicketNumber);
    }

    @Override
    public boolean equals(Object object) {
        return object instanceof Reader other
                && readerTicketNumber.equals(other.readerTicketNumber);
    }

    @Override
    public int hashCode() {
        return Objects.hash(readerTicketNumber);
    }
}
