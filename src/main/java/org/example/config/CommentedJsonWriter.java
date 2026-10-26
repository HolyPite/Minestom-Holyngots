package org.example.config;

import com.google.gson.Gson;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Serialises a config POJO as pretty JSON with {@code //} comments taken from {@link Comment}.
 * Nested POJOs become nested objects, also inside lists and maps; leaf values (numbers, strings,
 * booleans, enums, lists and maps of leaves) are written by Gson. {@code null} fields are skipped.
 * Inside lists and maps, a class's field comments are written only the first time it appears, so a
 * list of twenty entries does not repeat the same explanations twenty times.
 */
final class CommentedJsonWriter {

    private static final String INDENT = "  ";

    private CommentedJsonWriter() {}

    static String write(Object pojo, Gson gson) throws IllegalAccessException {
        StringBuilder out = new StringBuilder();
        Comment header = pojo.getClass().getAnnotation(Comment.class);
        if (header != null) comment(out, header.value(), "");
        new Context(gson).object(out, pojo, "", true);
        return out.append('\n').toString();
    }

    /** {@code value} (an object, a map or a list) under a header comment: one part of a folder config. */
    static String writeValue(Object value, Gson gson, String header) throws IllegalAccessException {
        StringBuilder out = new StringBuilder();
        if (header != null && !header.isBlank()) comment(out, header, "");
        Context context = new Context(gson);
        if (isPojo(value)) context.object(out, value, "", true);
        else context.value(out, value, "", true);
        return out.append('\n').toString();
    }

    /** Only {@code fields} of {@code pojo}, as an object under a header comment: one part of a folder config. */
    static String writeFields(Object pojo, List<Field> fields, Gson gson, String header) throws IllegalAccessException {
        StringBuilder out = new StringBuilder();
        if (header != null && !header.isBlank()) comment(out, header, "");
        new Context(gson).fields(out, pojo, fields, "", true);
        return out.append('\n').toString();
    }

    private static final class Context {
        private final Gson gson;
        private final Set<Class<?>> documented = new HashSet<>();

        Context(Gson gson) {
            this.gson = gson;
        }

        void object(StringBuilder out, Object pojo, String indent, boolean withComments) throws IllegalAccessException {
            fields(out, pojo, dataFields(pojo.getClass()), indent, withComments);
        }

        void fields(StringBuilder out, Object pojo, List<Field> declared, String indent, boolean withComments) throws IllegalAccessException {
            withComments = documented.add(pojo.getClass()) || withComments;
            List<Field> fields = new ArrayList<>();
            for (Field f : declared) {
                f.setAccessible(true);
                if (f.get(pojo) != null) fields.add(f);
            }
            String inner = indent + INDENT;
            out.append("{\n");
            for (int i = 0; i < fields.size(); i++) {
                Field f = fields.get(i);
                Object value = f.get(pojo);
                Comment c = withComments ? f.getAnnotation(Comment.class) : null;
                if (c != null) {
                    if (i > 0 && isStructured(value)) out.append('\n');
                    comment(out, c.value(), inner);
                }
                out.append(inner).append('"').append(f.getName()).append("\": ");
                value(out, value, inner, withComments);
                out.append(i < fields.size() - 1 ? ",\n" : "\n");
            }
            out.append(indent).append('}');
        }

        /** {@code withComments} = the enclosing object is documented, so a nested object is too. */
        void value(StringBuilder out, Object value, String indent, boolean withComments) throws IllegalAccessException {
            if (isPojo(value)) {
                object(out, value, indent, withComments);
            } else if (value instanceof Collection<?> list && containsStructured(list)) {
                String inner = indent + INDENT;
                out.append("[\n");
                int i = 0;
                for (Object element : list) {
                    out.append(inner);
                    value(out, element, inner, false);
                    out.append(++i < list.size() ? ",\n" : "\n");
                }
                out.append(indent).append(']');
            } else if (value instanceof Map<?, ?> map && containsStructured(map.values())) {
                String inner = indent + INDENT;
                out.append("{\n");
                int i = 0;
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    out.append(inner).append(gson.toJson(String.valueOf(e.getKey()))).append(": ");
                    value(out, e.getValue(), inner, false);
                    out.append(++i < map.size() ? ",\n" : "\n");
                }
                out.append(indent).append('}');
            } else {
                out.append(gson.toJson(value).replace("\n", "\n" + indent));
            }
        }
    }

    /** The fields a config file holds: neither static, transient nor synthetic, in declaration order. */
    static List<Field> dataFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Field f : type.getDeclaredFields()) {
            int mod = f.getModifiers();
            if (Modifier.isStatic(mod) || Modifier.isTransient(mod) || f.isSynthetic()) continue;
            fields.add(f);
        }
        return fields;
    }

    private static boolean isStructured(Object value) {
        return isPojo(value)
                || value instanceof Collection<?> c && containsStructured(c)
                || value instanceof Map<?, ?> m && containsStructured(m.values());
    }

    private static boolean containsStructured(Collection<?> values) {
        for (Object v : values) if (isStructured(v)) return true;
        return false;
    }

    private static boolean isPojo(Object value) {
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
