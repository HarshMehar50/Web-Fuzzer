package org.example.webfuzzer.wordlist;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/*
  Streams words from a wordlist file without loading it all into memory.
  Blank lines and lines starting with '#' are skipped; surrounding whitespace is trimmed.
  Invalid UTF-8 bytes (common in big wordlists) are replaced instead of crashing the run.
 */
public final class WordlistReader {

    private WordlistReader() {
    }

    // Returns a lazy stream of words. Close it (try-with-resources) to release the file.
    public static Stream<String> words(Path file) {
        BufferedReader reader;
        try {
            // InputStreamReader with a Charset replaces malformed input rather than throwing.
            reader = new BufferedReader(new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot open wordlist " + file, e);
        }
        return reader.lines()
                .map(WordlistReader::clean)
                .filter(WordlistReader::isWord)
                .onClose(() -> {
                    try {
                        reader.close();
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
    }

    // Number of words the run will try (same rules as words()). Reads the file once.
    public static long count(Path file) {
        try (Stream<String> s = words(file)) {
            return s.count();
        }
    }

    static String clean(String line) {
        if (!line.isEmpty() && line.charAt(0) == '﻿') { // UTF-8 byte order mark
            line = line.substring(1);
        }
        return line.strip();
    }

    static boolean isWord(String line) {
        return !line.isEmpty() && !line.startsWith("#");
    }
}
