package org.example.webfuzzer.wordlist;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WordlistReaderTest {

    @TempDir
    Path tmp;

    private List<String> read(Path file) {
        try (Stream<String> s = WordlistReader.words(file)) {
            return s.toList();
        }
    }

    @Test
    void skipsBlankLinesAndComments() throws Exception {
        Path f = Files.writeString(tmp.resolve("w.txt"), "# comment\nadmin\n\n   \nlogin\n#another\n");
        assertEquals(List.of("admin", "login"), read(f));
    }

    @Test
    void trimsWhitespaceAndWindowsLineEndings() throws Exception {
        Path f = Files.writeString(tmp.resolve("w.txt"), "  admin  \r\nlogin\r\n");
        assertEquals(List.of("admin", "login"), read(f));
    }

    @Test
    void stripsByteOrderMark() throws Exception {
        Path f = Files.writeString(tmp.resolve("w.txt"), "﻿admin\n");
        assertEquals(List.of("admin"), read(f));
    }

    @Test
    void countUsesSameRulesAsWords() throws Exception {
        Path f = Files.writeString(tmp.resolve("w.txt"), "# c\na\n\nb\n  \nc\n");
        assertEquals(3, WordlistReader.count(f));
    }

    @Test
    void invalidUtf8DoesNotCrash() throws Exception {
        Path f = tmp.resolve("w.txt");
        Files.write(f, new byte[]{'a', 'b', (byte) 0xFF, '\n', 'o', 'k', '\n'});
        assertEquals(2, read(f).size());
    }
}
