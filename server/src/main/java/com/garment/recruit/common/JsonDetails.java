package com.garment.recruit.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

public final class JsonDetails {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonDetails() {}

    public static String note(String note) {
        return of("note", note);
    }

    public static String of(String key, Object value) {
        ObjectNode node = MAPPER.createObjectNode();
        if (value instanceof Number number) node.put(key, number.longValue());
        else if (value instanceof Boolean bool) node.put(key, bool);
        else node.put(key, value == null ? "" : value.toString());
        return node.toString();
    }
}
