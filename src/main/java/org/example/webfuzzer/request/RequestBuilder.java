package org.example.webfuzzer.request;

import org.example.webfuzzer.config.FuzzConfig;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

/*
  Builds the request for one word by replacing every FUZZ in the URL, header names and values, and body.

  In the URL the word is percent-encoded where needed so the URI stays valid.
  In headers and the body the word is inserted exactly as written in the wordlist.
 */
public final class RequestBuilder {

    private static final String HEX = "0123456789ABCDEF";

    /*
      ASCII characters left as they are. Everything else (spaces, quotes, &lt;, &gt;, '#', non-ASCII…)
      is percent-encoded so the URI stays valid. '%' is kept so wordlists can carry pre-encoded payloads.
     */
    private static final String SAFE_CHARS = "-._~:/?[]@!$&'()*+,;=%";

    private final String template;
    private final RequestOptions options;

    public RequestBuilder(String urlTemplate) {
        this(urlTemplate, RequestOptions.defaults());
    }

    public RequestBuilder(String urlTemplate, RequestOptions options) {
        this.template = urlTemplate;
        this.options = options;
    }

    /*
      @throws IllegalArgumentException if the resulting URL is not a valid URI
     */
    public FuzzRequest build(String word) {
        String kw = FuzzConfig.KEYWORD;
        List<Header> headers = options.headers().stream().map(h -> h.replace(kw, word)).toList();
        String body = options.body() == null ? null : options.body().replace(kw, word);
        return new FuzzRequest(buildUri(word), options.method(), headers, body);
    }

    public URI buildUri(String word) {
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
