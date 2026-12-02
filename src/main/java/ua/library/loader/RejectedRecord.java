package ua.library.loader;

import java.util.List;

public record RejectedRecord(int recordNumber, String identity, List<String> violations) {
}
