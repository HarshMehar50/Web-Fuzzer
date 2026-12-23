package org.example.webfuzzer.filter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NumberSetTest {

    @Test
    void singleValuesAndRanges() {
        NumberSet s = NumberSet.parse("200, 301-303 ,404");
        assertTrue(s.contains(200));
        assertTrue(s.contains(301));
        assertTrue(s.contains(302));
        assertTrue(s.contains(303));
        assertTrue(s.contains(404));
        assertFalse(s.contains(201));
        assertFalse(s.contains(304));
    }

    @Test
    void allMatchesEverything() {
        NumberSet s = NumberSet.parse("ALL");
        assertSame(NumberSet.ALL, s);
        assertTrue(s.contains(0));
        assertTrue(s.contains(599));
        assertTrue(s.contains(10_000_000));
    }

    @Test
    void blankOrNullMatchesNothing() {
        assertTrue(NumberSet.parse(null).isEmpty());
        assertTrue(NumberSet.parse("  ").isEmpty());
        assertFalse(NumberSet.parse(null).contains(200));
    }

    @Test
    void zeroIsAValidValue() {
        assertTrue(NumberSet.parse("0").contains(0));
    }

    @Test
    void rejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> NumberSet.parse("abc"));
        assertThrows(IllegalArgumentException.class, () -> NumberSet.parse("200,,301"));
        assertThrows(IllegalArgumentException.class, () -> NumberSet.parse("300-200"));
        assertThrows(IllegalArgumentException.class, () -> NumberSet.parse("-5"));
        assertThrows(IllegalArgumentException.class, () -> NumberSet.parse("200-"));
    }

    @Test
    void toStringKeepsSpec() {
        assertEquals("200,301-399", NumberSet.parse(" 200,301-399 ").toString());
    }
}
