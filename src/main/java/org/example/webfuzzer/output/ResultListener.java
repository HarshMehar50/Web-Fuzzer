package org.example.webfuzzer.output;

import org.example.webfuzzer.model.FuzzResult;

/*
  Receives results as the engine produces them. Reporters (console, file…) implement this.
 */
public interface ResultListener {

    void onResult(FuzzResult result);

    // Called when a request could not be completed (timeout, connection refused, bad URL…).
    void onError(String word, String target, Exception error);
}
