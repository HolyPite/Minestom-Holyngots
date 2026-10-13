package org.example.config;

import com.google.gson.Gson;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Serialises a config POJO as pretty JSON with {@code //} comments taken from {@link Comment}.
 * Nested POJOs become nested objects; leaf values (numbers, strings, booleans, enums, lists, maps)
 * are written by Gson.
 */
final class CommentedJsonWriter {

    private static final String INDENT = "  ";

    private CommentedJsonWriter() {}

    static String write(Object pojo, Gson gson) throws IllegalAccessException {
        StringBuilder out = new StringBuilder();
        Comment header = pojo.getClass().getAnnotation(Comment.class);
        if (header != null) comment(out, header.value(), "");
        object(out, pojo, gson, "");
        return out.append('\n').toString();
    }

    private static void object(StringBuilder out, Object pojo, Gson gson, String indent) throws IllegalAccessException {
        List<Field> fields = new ArrayList<>();
        for (Field f : pojo.getClass().getDeclaredFields()) {
            int mod = f.getModifiers();
            if (Modifier.isStatic(mod) || Modifier.isTransient(mod) || f.isSynthetic()) continue;
            f.setAccessible(true);
            fields.add(f);
        }
        String inner = indent + INDENT;
        out.append("{\n");
        for (int i = 0; i < fields.size(); i++) {
            Field f = fields.get(i);
            Comment c = f.getAnnotation(Comment.class);
            if (c != null) {
                if (i > 0 && isNested(f.get(pojo))) out.append('\n');
                comment(out, c.value(), inner);
            }
            out.append(inner).append('"').append(f.getName()).append("\": ");
            Object value = f.get(pojo);
            if (isNested(value)) {
                object(out, value, gson, inner);
            } else {
                out.append(gson.toJson(value).replace("\n", "\n" + inner));
            }
            out.append(i < fields.size() - 1 ? ",\n" : "\n");
        }
        out.append(indent).append('}');
    }

    private static boolean isNested(Object value) {
        if (value == null) return false;
        Class<?> type = value.getClass();
        return !(type.isPrimitive() || value instanceof Number || value instanceof CharSequence
                || value instanceof Boolean || value instanceof Character || type.isEnum()
                || type.isArray() || value instanceof Collection || value instanceof Map);
    }

    private static void comment(StringBuilder out, String text, String indent) {
        for (String line : text.split("\n")) out.append(indent).append("// ").append(line).append('\n');
    }
}
