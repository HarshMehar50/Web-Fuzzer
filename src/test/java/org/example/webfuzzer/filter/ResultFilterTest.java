package org.example.webfuzzer.filter;

import org.example.webfuzzer.model.FuzzResult;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class ResultFilterTest {

    private static FuzzResult result(int status, long size, int words, int lines) {
        return new FuzzResult("w", URI.create("http://h/w"), status, size, words, lines, Duration.ZERO);
    }

    private static ResultFilter filter(String mc, String fc, String fs, String fw, String fl) {
        return new ResultFilter(NumberSet.parse(mc), NumberSet.parse(fc), NumberSet.parse(fs),
                NumberSet.parse(fw), NumberSet.parse(fl));
    }

    @Test
    void defaultsMatchCommonInterestingCodes() {
        ResultFilter f = ResultFilter.defaults();
        for (int code : new int[]{200, 204, 301, 302, 307, 401, 403, 405}) {
            assertTrue(f.matches(result(code, 10, 1, 1)), "should match " + code);
        }
        assertFalse(f.matches(result(404, 10, 1, 1)));
        assertFalse(f.matches(result(500, 10, 1, 1)));
    }

    @Test
    void showAllMatchesEverything() {
        assertTrue(ResultFilter.showAll().matches(result(404, 0, 0, 0)));
        assertTrue(ResultFilter.showAll().matches(result(500, 0, 0, 0)));
    }

    @Test
    void eachFilterHidesItsOwnField() {
        FuzzResult r = result(200, 1234, 50, 10);
        assertTrue(filter("all", null, null, null, null).matches(r));
        assertFalse(filter("all", "200", null, null, null).matches(r), "filter code");
        assertFalse(filter("all", null, "1234", null, null).matches(r), "filter size");
        assertFalse(filter("all", null, "1000-2000", null, null).matches(r), "filter size range");
        assertFalse(filter("all", null, null, "50", null).matches(r), "filter words");
        assertFalse(filter("all", null, null, null, "10").matches(r), "filter lines");
        assertTrue(filter("all", "404", "0", "1", "1").matches(r), "non-matching filters keep it");
    }

    @Test
    void filterCodeBeatsMatchCode() {
        assertFalse(filter("200-299", "204", null, null, null).matches(result(204, 0, 0, 0)));
    }

    @Test
    void describesActiveFilters() {
        assertEquals("", ResultFilter.defaults().describeFilters());
        assertEquals("status 404, size 0,1234, lines 3",
                filter("all", "404", "0,1234", null, "3").describeFilters());
    }
}
