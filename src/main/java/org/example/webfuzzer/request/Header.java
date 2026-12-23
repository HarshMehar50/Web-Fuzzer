package org.example.webfuzzer.request;

import java.util.Objects;

/*
  One HTTP header, e.g. "X-Api-Key: FUZZ". The name and the value may both contain the FUZZ keyword.
 */
public record Header(String name, String value) {

    public Header {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(value, "value");
    }

    /*
      Parses "Name: value". Everything after the first ':' is the value (so values may contain ':').
      Throws IllegalArgumentException with a readable message on bad input.
     */
    public static Header parse(String raw) {
        int colon = raw.indexOf(':');
        if (colon <= 0) {
            throw new IllegalArgumentException("Header must look like 'Name: value', got: '" + raw + "'");
        }
        String name = raw.substring(0, colon).strip();
        String value = raw.substring(colon + 1).strip();
        if (name.isEmpty() || name.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("Invalid header name in: '" + raw + "'");
        }
        return new Header(name, value);
    }

    public Header replace(String keyword, String word) {
        return new Header(name.replace(keyword, word), value.replace(keyword, word));
    }

    public boolean contains(String keyword) {
        return name.contains(keyword) || value.contains(keyword);
    }

    public boolean hasName(String other) {
        return name.equalsIgnoreCase(other);
    }

    @Override
    public String toString() {
        return name + ": " + value;
    }
}
