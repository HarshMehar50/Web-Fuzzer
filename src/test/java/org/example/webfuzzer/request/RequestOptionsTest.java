package org.example.webfuzzer.request;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RequestOptionsTest {

    @Test
    void parsesHeaders() {
        assertEquals(new Header("X-Api-Key", "abc"), Header.parse("X-Api-Key: abc"));
        assertEquals(new Header("Referer", "http://a:8080/x"), Header.parse("Referer:http://a:8080/x"));
        assertEquals(new Header("X-Empty", ""), Header.parse("X-Empty:"));
    }

    @Test
    void rejectsBadHeaders() {
        assertThrows(IllegalArgumentException.class, () -> Header.parse("no colon"));
        assertThrows(IllegalArgumentException.class, () -> Header.parse(": value"));
        assertThrows(IllegalArgumentException.class, () -> Header.parse("Bad Name: value"));
    }

    @Test
    void defaultsToGetWithoutBody() {
        RequestOptions o = RequestOptions.create(null, null, null, null, false);
        assertEquals("GET", o.method());
        assertTrue(o.headers().isEmpty());
        assertNull(o.body());
    }

    @Test
    void bodyMeansPostWithFormContentType() {
        RequestOptions o = RequestOptions.create(null, null, null, "a=1", false);
        assertEquals("POST", o.method());
        assertEquals(List.of(new Header("Content-Type", RequestOptions.FORM_CONTENT_TYPE)), o.headers());
    }

    @Test
    void ownContentTypeAndMethodAreKept() {
        RequestOptions o = RequestOptions.create("put", List.of("content-type: application/json"), null, "{}", true);
        assertEquals("PUT", o.method());
        assertEquals(List.of(new Header("content-type", "application/json")), o.headers());
        assertTrue(o.followRedirects());
    }

    @Test
    void cookieBecomesHeader() {
        RequestOptions o = RequestOptions.create(null, null, " a=1; b=2 ", null, false);
        assertEquals(List.of(new Header("Cookie", "a=1; b=2")), o.headers());
    }

    @Test
    void findsKeywordInHeadersOrBody() {
        assertFalse(RequestOptions.create(null, List.of("A: b"), null, "x", false).containsKeyword("FUZZ"));
        assertTrue(RequestOptions.create(null, List.of("A: FUZZ"), null, null, false).containsKeyword("FUZZ"));
        assertTrue(RequestOptions.create(null, null, "s=FUZZ", null, false).containsKeyword("FUZZ"));
        assertTrue(RequestOptions.create(null, null, null, "p=FUZZ", false).containsKeyword("FUZZ"));
    }

    @Test
    void validateRejectsBadMethodAndForbiddenHeaders() {
        assertThrows(IllegalArgumentException.class,
                () -> RequestOptions.create("GE T", null, null, null, false).validate());
        var e = assertThrows(IllegalArgumentException.class,
                () -> RequestOptions.create(null, List.of("Content-Length: 5"), null, null, false).validate());
        assertTrue(e.getMessage().contains("Content-Length"));
        assertDoesNotThrow(() -> RequestOptions.create("HEAD", List.of("Host: x"), null, null, false).validate());
    }
}
