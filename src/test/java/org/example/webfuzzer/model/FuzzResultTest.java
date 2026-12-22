package org.example.webfuzzer.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FuzzResultTest {

    @Test
    void countsWords() {
        assertEquals(0, FuzzResult.countWords(""));
        assertEquals(0, FuzzResult.countWords("   \n "));
        assertEquals(3, FuzzResult.countWords("one two\nthree"));
        assertEquals(2, FuzzResult.countWords("  <html>   </html>  "));
    }

    @Test
    void countsLines() {
        assertEquals(0, FuzzResult.countLines(""));
        assertEquals(1, FuzzResult.countLines("one"));
        assertEquals(1, FuzzResult.countLines("one\n"));
        assertEquals(2, FuzzResult.countLines("one\ntwo"));
        assertEquals(3, FuzzResult.countLines("a\n\nb\n"));
    }
}
