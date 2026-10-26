package org.example.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * In a config registered as a folder ({@link ConfigService#register} with a path without {@code .json5}), the file
 * of the folder this field lives in: {@code <folder>/<value>.json5}. Several fields may share a file. A file holding
 * one single object field contains that object directly; otherwise the fields are its keys. Fields with neither
 * this annotation nor {@link ConfigFolder} go to {@code <folder>/general.json5}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface ConfigFile {
    String value();
}
