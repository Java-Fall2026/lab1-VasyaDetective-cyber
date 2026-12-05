package ua.library.util;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.library.exception.InvalidDataException;
import ua.library.model.Author;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class CsvLoader {
    private static final Logger log = LoggerFactory.getLogger(CsvLoader.class);
    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    public static List<Author> loadAuthors(String filePath) {
        List<Author> authors = new ArrayList<>();
        log.info("Starting to load authors from file: {}", filePath);

        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            br.readLine();
            int lineNumber = 1;
            String line;

            while ((line = br.readLine()) != null) {
                lineNumber++;
                try {
                    authors.add(parseAuthor(line, lineNumber));
                } catch (InvalidDataException e) {
                    log.warn("Skipped invalid row {}: {}", lineNumber, e.getMessage());
                }
            }
        } catch (FileNotFoundException e) {
            log.error("File not found: {}", filePath, e);
        } catch (IOException e) {
            log.error("Error reading file: {}", filePath, e);
        } finally {
            log.info("Finished reading process. Successfully loaded {} authors.", authors.size());
        }

        return authors;
    }

    private static Author parseAuthor(String line, int lineNumber) throws InvalidDataException {
        String[] parts = line.split(",", -1);

        try {
            if (parts.length != 3) {
                throw new InvalidDataException("Row " + lineNumber + ": Invalid column count");
            }
            String code = parts[0].trim();
            String name = parts[1].trim();
            int birthYear = Integer.parseInt(parts[2].trim());
            Author author = Author.of(code, name, birthYear);

            Set<ConstraintViolation<Author>> violations = VALIDATOR.validate(author);
            if (!violations.isEmpty()) {
                String details = violations.stream()
                        .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                        .sorted()
                        .collect(Collectors.joining("; "));
                throw new InvalidDataException("Row " + lineNumber + ": " + details);
            }
            return author;
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            throw new InvalidDataException("Row " + lineNumber + ": " + e.getMessage(), e);
        }
    }
}