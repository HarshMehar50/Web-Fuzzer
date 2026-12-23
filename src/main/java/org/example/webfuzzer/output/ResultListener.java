package org.example.webfuzzer.output;

import org.example.webfuzzer.engine.FuzzSummary;
import org.example.webfuzzer.model.FuzzResult;

/*
  Receives results as the engine produces them. Reporters (console, file…) implement this.

  onResult and onError are called from many threads at once, so implementations must be thread-safe.
  onStart is called once before any request, onFinish once after all of them.
 */
public interface ResultListener {

    default void onStart(long totalWords) {
    }

    void onResult(FuzzResult result);

    // Called when a request could not be completed (timeout, connection refused, bad URL…).
    void onError(String word, String target, Exception error);

    default void onFinish(FuzzSummary summary) {
    }
}
