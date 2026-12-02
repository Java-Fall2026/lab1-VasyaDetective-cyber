package ua.library.loader;

import java.util.List;

public record LoadResult(int read, int added, List<RejectedRecord> rejected) {
}
