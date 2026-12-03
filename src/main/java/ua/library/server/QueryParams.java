package ua.library.server;

import jakarta.servlet.http.HttpServletRequest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

final class QueryParams {
    private static final int DEFAULT_MIN_YEAR = 0;
    private static final int DEFAULT_MAX_YEAR = 9999;

    private QueryParams() {
    }

    static Map<String, String> parse(HttpServletRequest request, Set<String> allowed) {
        Map<String, String> result = new LinkedHashMap<>();
        for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
            String name = entry.getKey();
            if (!allowed.contains(name)) {
                throw HttpException.badRequest("Невідомий параметр запиту: " + name);
            }
            String[] values = entry.getValue();
            if (values.length != 1) {
                throw HttpException.badRequest("Параметр " + name + " має бути вказаний один раз");
            }
            if (values[0].isBlank()) {
                throw HttpException.badRequest("Параметр " + name + " не може бути порожнім");
            }
            result.put(name, values[0].trim());
        }
        return result;
    }

    static Integer integer(Map<String, String> params, String name) {
        String value = params.get(name);
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException exception) {
            throw HttpException.badRequest("Параметр " + name + " має бути цілим числом");
        }
    }

    static int[] yearRange(Map<String, String> params) {
        Integer min = integer(params, "minYear");
        Integer max = integer(params, "maxYear");
        if (min == null && max == null) {
            return null;
        }
        int from = min == null ? DEFAULT_MIN_YEAR : min;
        int to = max == null ? DEFAULT_MAX_YEAR : max;
        if (from > to) {
            throw HttpException.badRequest("Параметр minYear не може бути більшим за maxYear");
        }
        return new int[] {from, to};
    }
}