package org.example.webfuzzer.filter;

import org.example.webfuzzer.model.FuzzResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/*
  Decides which results are shown.

  A result is shown when its status is in matchCodes AND none of the filters hit it:
  not in filterCodes, and its size / word count / line count is not in filterSizes / filterWords / filterLines.
 */
public record ResultFilter(NumberSet matchCodes, NumberSet filterCodes, NumberSet filterSizes,
                           NumberSet filterWords, NumberSet filterLines) {

    public static final String DEFAULT_MATCH_CODES = "200,204,301,302,307,401,403,405";

    public ResultFilter {
        Objects.requireNonNull(matchCodes, "matchCodes");
        Objects.requireNonNull(filterCodes, "filterCodes");
        Objects.requireNonNull(filterSizes, "filterSizes");
        Objects.requireNonNull(filterWords, "filterWords");
        Objects.requireNonNull(filterLines, "filterLines");
    }

    // Default status matcher and no filters.
    public static ResultFilter defaults() {
        return new ResultFilter(NumberSet.parse(DEFAULT_MATCH_CODES),
                NumberSet.NONE, NumberSet.NONE, NumberSet.NONE, NumberSet.NONE);
    }

    // Shows every result.
    public static ResultFilter showAll() {
        return new ResultFilter(NumberSet.ALL, NumberSet.NONE, NumberSet.NONE, NumberSet.NONE, NumberSet.NONE);
    }

    public boolean matches(FuzzResult r) {
        return matchCodes.contains(r.status())
                && !filterCodes.contains(r.status())
                && !filterSizes.contains(r.size())
                && !filterWords.contains(r.words())
                && !filterLines.contains(r.lines());
    }

    // Human-readable list of active filters, e.g. "status 404, size 0,1234". Empty string if none.
    public String describeFilters() {
        List<String> parts = new ArrayList<>();
        if (!filterCodes.isEmpty()) parts.add("status " + filterCodes);
        if (!filterSizes.isEmpty()) parts.add("size " + filterSizes);
        if (!filterWords.isEmpty()) parts.add("words " + filterWords);
        if (!filterLines.isEmpty()) parts.add("lines " + filterLines);
        return String.join(", ", parts);
    }
}
