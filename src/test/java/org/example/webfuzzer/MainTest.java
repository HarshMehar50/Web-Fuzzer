package org.example.webfuzzer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class MainTest {

    @TempDir
    Path tmp;

    private final StringWriter out = new StringWriter();
    private final StringWriter err = new StringWriter();

    private int run(String... args) {
        CommandLine cmd = new CommandLine(new Main());
        cmd.setOut(new PrintWriter(out));
        cmd.setErr(new PrintWriter(err));
        return cmd.execute(args);
    }

    @Test
    void fuzzesTargetAndPrintsResults() throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), "admin\nmissing\n");
        try (TestServer server = new TestServer()) {
            int code = run("-u", server.baseUrl() + "/FUZZ", "-w", words.toString());

            assertEquals(0, code);
            String output = out.toString();
            assertTrue(output.contains("admin"), output);
            assertFalse(output.contains("missing"), "404 should be hidden by default:\n" + output);
            assertTrue(output.contains("Done: 2 requests, 1 matched, 0 errors"), output);
        }
    }

    @Test
    void matchAllShowsNotFound() throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), "admin\nmissing\n");
        try (TestServer server = new TestServer()) {
            int code = run("-u", server.baseUrl() + "/FUZZ", "-w", words.toString(), "-mc", "all");
            assertEquals(0, code);
            assertTrue(out.toString().contains("missing"), out.toString());
        }
    }

    @Test
    void filterOptionsAreAppliedAndShownInBanner() throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), "admin\nlogin\n");
        try (TestServer server = new TestServer()) {
            int code = run("-u", server.baseUrl() + "/FUZZ", "-w", words.toString(), "-fc", "302", "-fw", "99");
            assertEquals(0, code);
            String output = out.toString();
            assertTrue(output.contains("Filter   : status 302, words 99"), output);
            assertTrue(output.contains("admin"), output);
            assertFalse(output.contains("login"), output);
        }
    }

    @Test
    void invalidFilterValueIsRejected() throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), "admin\n");
        int code = run("-u", "http://localhost/FUZZ", "-w", words.toString(), "-fs", "12a");
        assertEquals(2, code);
        assertTrue(err.toString().contains("Invalid value for -fs"), err.toString());
    }

    @Test
    void unreachableTargetExitsOne() throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), "admin\n");
        int closedPort;
        try (ServerSocket s = new ServerSocket(0)) {
            closedPort = s.getLocalPort();
        }
        int code = run("-u", "http://127.0.0.1:" + closedPort + "/FUZZ", "-w", words.toString());
        assertEquals(1, code);
        assertTrue(err.toString().contains("[error]"));
    }

    @Test
    void threadsOptionIsAccepted() throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), "admin\n");
        try (TestServer server = new TestServer()) {
            int code = run("-u", server.baseUrl() + "/FUZZ", "-w", words.toString(), "-t", "5");
            assertEquals(0, code);
            assertTrue(out.toString().contains("Threads  : 5"), out.toString());
        }
    }

    @Test
    void invalidThreadCountIsRejected() throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), "admin\n");
        int code = run("-u", "http://localhost/FUZZ", "-w", words.toString(), "-t", "0");
        assertEquals(2, code);
        assertTrue(err.toString().contains("Threads must be between"), err.toString());
    }

    @Test
    void missingRequiredOptionsFail() {
        int code = run();
        assertEquals(2, code);
        assertTrue(err.toString().contains("Missing required options"));
    }

    @Test
    void invalidUrlReportsUsageError() throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), "admin\n");
        int code = run("-u", "http://localhost:8080/admin", "-w", words.toString());
        assertEquals(2, code);
        assertTrue(err.toString().contains("FUZZ"));
    }

    @Test
    void helpExitsZero() {
        assertEquals(0, run("--help"));
        assertTrue(out.toString().contains("--wordlist"));
    }
}
