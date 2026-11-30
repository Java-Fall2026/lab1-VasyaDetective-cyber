package ua.library.loader;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.library.exception.DuplicateIdentityException;
import ua.library.repository.GenericRepository;
import ua.library.storage.FileStorage;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class DataLoader<T> {
    private static final Logger log = LoggerFactory.getLogger(DataLoader.class);

    private final FileStorage<T> storage;
    private final GenericRepository<T> repository;
    private final Validator validator;

    public DataLoader(FileStorage<T> storage, GenericRepository<T> repository, Validator validator) {
        this.storage = storage;
        this.repository = repository;
        this.validator = validator;
    }

    public LoadResult load(Path file) {
        List<T> items;
        try {
            items = storage.load(file);
        } catch (IOException | RuntimeException exception) {
            log.error("Could not read data file '{}'", file, exception);
            return new LoadResult(0, 0, List.of(new RejectedRecord(0, file.toString(),
                    List.of("File could not be read: " + exception.getMessage()))));
        }

        List<RejectedRecord> rejected = new ArrayList<>();
        int added = 0;
        for (int index = 0; index < items.size(); index++) {
            T item = items.get(index);
            List<String> violations = validator.validate(item).stream()
                    .map(this::violationMessage)
                    .toList();
            if (!violations.isEmpty()) {
                rejected.add(reject(index + 1, item, violations));
                continue;
            }
            try {
                repository.add(item);
                added++;
            } catch (DuplicateIdentityException | IllegalArgumentException exception) {
                rejected.add(reject(index + 1, item, List.of(exception.getMessage())));
            }
        }
        log.info("Loaded file '{}': read {}, added {}, rejected {}", file, items.size(), added, rejected.size());
        for (RejectedRecord record : rejected) {
            log.warn("Rejected record {} from '{}': {}", record.recordNumber(), file, record.violations());
        }
        return new LoadResult(items.size(), added, List.copyOf(rejected));
    }

    private String violationMessage(ConstraintViolation<T> violation) {
        return violation.getPropertyPath() + ": " + violation.getMessage();
    }

    private RejectedRecord reject(int number, T item, List<String> violations) {
        String identity = String.valueOf(item);
        return new RejectedRecord(number, identity, violations);
    }
}
