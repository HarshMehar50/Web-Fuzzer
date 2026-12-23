package org.example.webfuzzer.request;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RequestBuilderTest {

    @Test
    void replacesKeywordInPath() {
        assertEquals("http://host/admin", new RequestBuilder("http://host/FUZZ").buildUri("admin").toString());
    }

    @Test
    void replacesEveryOccurrence() {
        assertEquals("http://host/a/a.bak",
                new RequestBuilder("http://host/FUZZ/FUZZ.bak").buildUri("a").toString());
    }

    @Test
    void replacesKeywordInQuery() {
        assertEquals("http://host/s?q=x", new RequestBuilder("http://host/s?q=FUZZ").buildUri("x").toString());
    }

    @Test
    void replacesKeywordInHeadersAndBodyWithoutEncoding() {
        RequestOptions opts = RequestOptions.create("PUT",
                List.of("X-Token: FUZZ", "FUZZ-Name: v"), "id=FUZZ", "{\"q\":\"FUZZ\"}", false);
        FuzzRequest req = new RequestBuilder("http://host/api", opts).build("a b<c>");

        assertEquals("PUT", req.method());
        assertEquals("http://host/api", req.uri().toString());
        assertEquals(new Header("X-Token", "a b<c>"), req.headers().get(0));
        assertEquals(new Header("a b<c>-Name", "v"), req.headers().get(1));
        assertEquals(new Header("Cookie", "id=a b<c>"), req.headers().get(2));
        assertEquals("{\"q\":\"a b<c>\"}", req.body());
    }

    @Test
    void urlIsEncodedButHeaderIsNot() {
        RequestOptions opts = RequestOptions.create(null, List.of("X-W: FUZZ"), null, null, false);
        FuzzRequest req = new RequestBuilder("http://host/FUZZ", opts).build("a b");
        assertEquals("http://host/a%20b", req.uri().toString());
        assertEquals("a b", req.headers().get(0).value());
        assertNull(req.body());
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
