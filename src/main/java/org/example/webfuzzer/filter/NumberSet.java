package org.example.webfuzzer.filter;

import java.util.ArrayList;
import java.util.List;

/*
  A set of non-negative numbers written as a comma-separated list of values and ranges,
  e.g. "200,204,301-308". The word "all" matches every number; an empty set matches none.
 */
public final class NumberSet {

    public static final NumberSet ALL = new NumberSet("all", List.of(new long[]{0, Long.MAX_VALUE}));
    public static final NumberSet NONE = new NumberSet("", List.of());

    private final String spec;
    private final List<long[]> ranges; // each entry is {from, to}, inclusive

    private NumberSet(String spec, List<long[]> ranges) {
        this.spec = spec;
        this.ranges = ranges;
    }

    /*
      Parses a spec like "200,301-399". Null or blank gives NONE, "all" gives ALL.
      Throws IllegalArgumentException with a readable message on bad input.
     */
    public static NumberSet parse(String spec) {
        if (spec == null || spec.isBlank()) {
            return NONE;
        }
        String trimmed = spec.strip();
        if (trimmed.equalsIgnoreCase("all")) {
            return ALL;
        }

        List<long[]> ranges = new ArrayList<>();
        for (String part : trimmed.split(",")) {
            String p = part.strip();
            if (p.isEmpty()) {
                throw new IllegalArgumentException("Empty value in list: '" + spec + "'");
            }
            int dash = p.indexOf('-');
            if (dash < 0) {
                long v = parseNumber(p, spec);
                ranges.add(new long[]{v, v});
            } else {
                long from = parseNumber(p.substring(0, dash).strip(), spec);
                long to = parseNumber(p.substring(dash + 1).strip(), spec);
                if (from > to) {
                    throw new IllegalArgumentException("Range start is bigger than its end: '" + p + "'");
                }
                ranges.add(new long[]{from, to});
            }
        }
        return new NumberSet(trimmed, List.copyOf(ranges));
    }

    private static long parseNumber(String s, String spec) {
        try {
            long v = Long.parseLong(s);
            if (v < 0) {
                throw new NumberFormatException();
            }
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not a valid number: '" + s + "' in '" + spec + "'");
        }
    }

    public boolean contains(long value) {
        for (long[] r : ranges) {
            if (value >= r[0] && value <= r[1]) {
                return true;
            }
        }
        return false;
    }

    public boolean isEmpty() {
        return ranges.isEmpty();
    }

    // The spec as the user wrote it (trimmed), handy for the startup banner.
    @Override
    public String toString() {
        return spec;
    }
}
