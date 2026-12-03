package ua.library.server;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

record PathRoute(Kind kind, String id) {

    enum Kind {
        COLLECTION,
        ITEM,
        UNKNOWN
    }

    static PathRoute parse(String pathInfo) {
        if (pathInfo == null || pathInfo.isEmpty() || "/".equals(pathInfo)) {
            return new PathRoute(Kind.COLLECTION, null);
        }
        String rest = pathInfo.substring(1);
        if (rest.isEmpty() || rest.contains("/")) {
            return new PathRoute(Kind.UNKNOWN, null);
        }
        return new PathRoute(Kind.ITEM, rest);
    }

    static String encodeSegment(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}