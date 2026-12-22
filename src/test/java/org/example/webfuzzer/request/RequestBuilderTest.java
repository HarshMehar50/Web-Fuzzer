package org.example.webfuzzer.request;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RequestBuilderTest {

    @Test
    void replacesKeywordInPath() {
        assertEquals("http://host/admin", new RequestBuilder("http://host/FUZZ").build("admin").toString());
    }

    @Test
    void replacesEveryOccurrence() {
        assertEquals("http://host/a/a.bak",
                new RequestBuilder("http://host/FUZZ/FUZZ.bak").build("a").toString());
    }

    @Test
    void replacesKeywordInQuery() {
        assertEquals("http://host/s?q=x", new RequestBuilder("http://host/s?q=FUZZ").build("x").toString());
    }

    @Test
    void encodesUnsafeCharacters() {
        assertEquals("my%20file%23.txt", RequestBuilder.encode("my file#.txt"));
        assertEquals("%3Cscript%3E", RequestBuilder.encode("<script>"));
        assertEquals("caf%C3%A9", RequestBuilder.encode("café"));
    }

    @Test
    void keepsPathAndPreEncodedCharacters() {
        assertEquals("api/v1/users", RequestBuilder.encode("api/v1/users"));
        assertEquals("%2e%2e/etc", RequestBuilder.encode("%2e%2e/etc"));
        assertEquals(".git", RequestBuilder.encode(".git"));
    }
}
