package ua.library.model;

import ua.common.BaseEntity;
import ua.library.util.LibraryUtils;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

public class Author extends BaseEntity {
    private final String authorCode;
    private final String name;
    private final int birthYear;

   @JsonCreator
   private Author(@JsonProperty("authorCode") String authorCode,
                  @JsonProperty("name") String name,
                  @JsonProperty("birthYear") int birthYear) {
    super();
    this.authorCode = LibraryUtils.processString(authorCode, "Author code");
    this.name = LibraryUtils.processString(name, "Author name");
    LibraryUtils.validateAuthorYear(birthYear);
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

   @Override
public String toString() {
    return "Author{" +
            "authorCode='" + authorCode + '\'' +
            ", name='" + name + '\'' +
            ", birthYear=" + birthYear +
            '}';
}
}
