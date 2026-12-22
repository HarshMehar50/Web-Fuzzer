package org.example.webfuzzer.model;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/*
  The outcome of one request: what was sent and what came back.
 */
public record FuzzResult(String word, URI uri, int status, long size, int words, int lines, Duration time) {

    // Builds a result from a raw response body, counting words and lines.
    public static FuzzResult of(String word, URI uri, int status, byte[] body, Duration time) {
        String text = new String(body, StandardCharsets.UTF_8);
        return new FuzzResult(word, uri, status, body.length, countWords(text), countLines(text), time);
    }

    // Number of whitespace-separated tokens.
    static int countWords(String text) {
        int count = 0;
        boolean inWord = false;
        for (int i = 0; i < text.length(); i++) {
            boolean space = Character.isWhitespace(text.charAt(i));
            if (!space && !inWord) {
                count++;
            }
            inWord = !space;
        }
        return count;
    }

    // Number of lines; an empty body has 0 lines, a trailing newline does not start a new one.
    static int countLines(String text) {
        if (text.isEmpty()) {
            return 0;
        }
        int count = 1;
        for (int i = 0; i < text.length() - 1; i++) {
            if (text.charAt(i) == '\n') {
                count++;
            }
        }
        return count;
    }
}
