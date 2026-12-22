package org.example.webfuzzer.request;

import org.example.webfuzzer.config.FuzzConfig;

import java.net.URI;
import java.nio.charset.StandardCharsets;

/*
  Builds the target URI for one word by replacing every FUZZ in the URL template.
 */
public final class RequestBuilder {

    private static final String HEX = "0123456789ABCDEF";

    /*
      ASCII characters left as they are. Everything else (spaces, quotes, &lt;, &gt;, '#', non-ASCII…)
      is percent-encoded so the URI stays valid. '%' is kept so wordlists can carry pre-encoded payloads.
     */
    private static final String SAFE_CHARS = "-._~:/?[]@!$&'()*+,;=%";

    private final String template;

    public RequestBuilder(String urlTemplate) {
        this.template = urlTemplate;
    }

    /*
      @throws IllegalArgumentException if the resulting URL is not a valid URI
     */
    public URI build(String word) {
        return URI.create(template.replace(FuzzConfig.KEYWORD, encode(word)));
    }

    static String encode(String word) {
        StringBuilder sb = new StringBuilder(word.length());
        for (byte b : word.getBytes(StandardCharsets.UTF_8)) {
            int c = b & 0xFF;
            if (isSafe(c)) {
                sb.append((char) c);
            } else {
                sb.append('%').append(HEX.charAt(c >> 4)).append(HEX.charAt(c & 0xF));
            }
        }
        return sb.toString();
    }

    private static boolean isSafe(int c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                || (c < 128 && SAFE_CHARS.indexOf(c) >= 0);
    }
}
