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

import jakarta.activation.MimeTypeEntry;
import jakarta.activation.MimeTypeRegistry;
import jakarta.activation.spi.MimeTypeRegistryProvider;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Test-only {@link MimeTypeRegistryProvider} that parses the classic
 * <code>mime.types</code> text format into an in-memory registry.
 * <p>
 * The API module ships no implementation (the reference implementation lives in
 * Eclipse Angus), so this provider lets the pure API be exercised in unit tests.
 * It is registered as a service under
 * {@code META-INF/services/jakarta.activation.spi.MimeTypeRegistryProvider}.
 */
public class TestMimeTypeRegistryProvider implements MimeTypeRegistryProvider {

    @Override
    public MimeTypeRegistry getByFileName(String name) throws IOException {
        try (InputStream in = Files.newInputStream(Paths.get(name))) {
            return getByInputStream(in);
        }
    }

    @Override
    public MimeTypeRegistry getByInputStream(InputStream inputStream) throws IOException {
        InMemoryRegistry registry = new InMemoryRegistry();
        try (BufferedReader reader =
                new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                parseLine(registry.entries, line);
            }
        }
        return registry;
    }

    @Override
    public MimeTypeRegistry getInMemory() {
        return new InMemoryRegistry();
    }

    /**
     * Parse one <code>mime.types</code> line of the form
     * <code>&lt;mimeType&gt; &lt;ext&gt; [ &lt;ext&gt; ... ]</code> and record each
     * extension. Blank lines and {@code #} comments are ignored.
     */
    private static void parseLine(Map<String, MimeTypeEntry> entries, String rawLine) {
        String line = rawLine.trim();
        if (line.isEmpty() || line.startsWith("#")) {
            return;
        }
        String[] tokens = line.split("\\s+");
        String type = tokens[0];
        for (int i = 1; i < tokens.length; i++) {
            entries.put(tokens[i], new MimeTypeEntry(type, tokens[i]));
        }
    }

    /** Minimal in-memory {@link MimeTypeRegistry} keyed by file extension. */
    public static class InMemoryRegistry implements MimeTypeRegistry {
        private final Map<String, MimeTypeEntry> entries = new LinkedHashMap<>();

        @Override
        public MimeTypeEntry getMimeTypeEntry(String file_ext) {
            return entries.get(file_ext);
        }

        @Override
        public void appendToRegistry(String mime_types) {
            for (String line : mime_types.split("\\R")) {
                parseLine(entries, line);
            }
        }
    }
}
