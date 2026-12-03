package ua.library.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import ua.common.BaseEntity;
import ua.library.validation.PastOrCurrentYear;

public class Author extends BaseEntity {

    @NotBlank(message = "Код автора не може бути порожнім")
    private final String authorCode;

    @NotBlank(message = "Ім'я автора не може бути порожнім")
    private final String name;

    @Min(value = 1800, message = "Рік народження автора має бути не менше 1800")
    @PastOrCurrentYear(message = "Рік народження автора не може бути у майбутньому")
    private final int birthYear;

    @JsonCreator
    private Author(@JsonProperty("authorCode") String authorCode,
                   @JsonProperty("name") String name,
                   @JsonProperty("birthYear") int birthYear) {
        super();
        this.authorCode = trimOrNull(authorCode);
        this.name = trimOrNull(name);
        this.birthYear = birthYear;
    }

    public static Author of(String authorCode, String name, int birthYear) {
        return new Author(authorCode, name, birthYear);
    }

    public String getAuthorCode() {
        return authorCode;
    }

    public String getName() {
        return name;
    }

    public int getBirthYear() {
        return birthYear;
    }

    private static String trimOrNull(String value) {
        return value == null ? null : value.trim();
    }

    @Override
    public String toString() {
        return "Author{" +
                "authorCode='" + authorCode + '\'' +
                ", name='" + name + '\'' +
                ", birthYear=" + birthYear +
                '}';
    }
}