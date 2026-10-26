package org.example.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * In a config registered as a folder, a {@code Map<String, …>} field stored one entry per file in the sub-folder
 * {@code <folder>/<value>/}: the file name (without {@code .json5}) is the key. With {@code depth = 2} the field is a
 * map of maps: {@code <value>/<key>/<subkey>.json5}. Adding a file adds an entry; deleting it removes it.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface ConfigFolder {
    String value();

    int depth() default 1;
}
