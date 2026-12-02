/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Distribution License v. 1.0, which is available at
 * http://www.eclipse.org/org/documents/edl-v10.php.
 *
 * SPDX-License-Identifier: BSD-3-Clause
 */

package org.eclipse.activation.api;

import jakarta.activation.FileTypeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Reproduces the bug where multiple {@code META-INF/mime.types} resources found
 * on the class path are not all loaded when the mappings are initialised.
 */
class MimetypesFileTypeMapTest {

    private ClassLoader originalContextClassLoader;

    @BeforeEach
    void rememberContextClassLoader() {
        originalContextClassLoader = Thread.currentThread().getContextClassLoader();
    }

    @AfterEach
    void restoreContextClassLoader() {
        Thread.currentThread().setContextClassLoader(originalContextClassLoader);
    }

    @Test
    void multipleMimeTypesResourcesOnClasspathAreAllLoaded() throws IOException {
        // Two "libraries", each shipping its own META-INF/mime.types resource.
        Path libA = writeMimeTypes("a", "image/pic-a ext1");
        Path libB = writeMimeTypes("b", "image/pic-b ext2");

        URLClassLoader loader = new URLClassLoader(
                new URL[] {
                        libA.toUri().toURL(),
                        libB.toUri().toURL(),
                },
                originalContextClassLoader);

        // MimetypesFileTypeMap resolves resources through the thread context
        // class loader, so make our resources visible.
        Thread.currentThread().setContextClassLoader(loader);
        try {
            // Initialise the mappings, as a typical application would.
            FileTypeMap map = FileTypeMap.getDefaultFileTypeMap();

            assertNotNull(map, "a FileTypeMap should be returned");
            assertEquals("image/pic-a", map.getContentType("sample.ext1"),
                    "mapping from the first META-INF/mime.types must be loaded");
            assertEquals("image/pic-b", map.getContentType("sample.ext2"),
                    "mapping from the second META-INF/mime.types must be loaded");
        } finally {
            loader.close();
        }
    }

    private static Path writeMimeTypes(String tag, String contents) throws IOException {
        Path dir = Files.createTempDirectory("mime-types-" + tag);
        Path meta = Files.createDirectories(dir.resolve("META-INF"));
        Files.write(meta.resolve("mime.types"),
                contents.getBytes(StandardCharsets.UTF_8));
        return dir;
    }
}
