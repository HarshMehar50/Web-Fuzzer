package org.example.webfuzzer.request;

import java.net.URI;
import java.util.List;

/*
  One concrete request, with FUZZ already replaced by a word. body is null when no body is sent.
 */
public record FuzzRequest(URI uri, String method, List<Header> headers, String body) {

    public FuzzRequest {
        headers = List.copyOf(headers);
    }
}
