package ua.library.server;

import ua.library.repository.SortOrder;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Stream;

record ListQuery(String sort, SortOrder order, Integer limit, int offset) {

    static ListQuery from(Map<String, String> params, Set<String> sortKeys) {
        String sort = params.get("sort");
        if (sort != null && !sortKeys.contains(sort)) {
            throw HttpException.badRequest("Невідомий sort: " + sort
                    + ". Допустимі значення: " + String.join(", ", new TreeSet<>(sortKeys)));
        }
        SortOrder order = parseOrder(params.get("order"));
        Integer limit = QueryParams.integer(params, "limit");
        if (limit != null && limit <= 0) {
            throw HttpException.badRequest("Параметр limit має бути додатним цілим числом");
        }
        Integer offset = QueryParams.integer(params, "offset");
        if (offset != null && offset < 0) {
            throw HttpException.badRequest("Параметр offset не може бути від'ємним");
        }
        return new ListQuery(sort, order, limit, offset == null ? 0 : offset);
    }

    <T> Comparator<T> comparator(Map<String, Comparator<T>> sortKeys, Function<T, String> identity) {
        Comparator<T> base = sort == null ? Comparator.comparing(identity) : sortKeys.get(sort);
        return order == SortOrder.DESC ? base.reversed() : base;
    }

    <T> List<T> page(List<T> items) {
        Stream<T> stream = items.stream().skip(offset);
        if (limit != null) {
            stream = stream.limit(limit);
        }
        return stream.toList();
    }

    private static SortOrder parseOrder(String value) {
        if (value == null) {
            return SortOrder.ASC;
        }
        try {
            return SortOrder.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw HttpException.badRequest("Параметр order має бути ASC або DESC");
        }
    }
}