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
    void fuzzesPostBodyHeadersAndCookies() throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), "secret\n");
        try (TestServer server = new TestServer()) {
            int code = run("-u", server.baseUrl() + "/admin", "-w", words.toString(),
                    "-d", "user=admin&pass=FUZZ", "-H", "X-Trace: t-FUZZ", "-b", "sid=1");
            assertEquals(0, code, err.toString());

            TestServer.Recorded r = server.received().get(0);
            assertEquals("POST", r.method());
            assertEquals("user=admin&pass=secret", r.body());
            assertEquals("t-secret", r.header("X-Trace"));
            assertEquals("sid=1", r.header("Cookie"));
            assertEquals("application/x-www-form-urlencoded", r.header("Content-Type"));

            String banner = out.toString();
            assertTrue(banner.contains("Target   : POST " + server.baseUrl() + "/admin"), banner);
            assertTrue(banner.contains("Body     : user=admin&pass=FUZZ"), banner);
            assertTrue(banner.contains("Header   : X-Trace: t-FUZZ"), banner);
        }
    }

    @Test
    void fuzzesVirtualHostsThroughHostHeader() throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), "dev\nstaging\n");
        try (TestServer server = new TestServer()) {
            int code = run("-u", server.baseUrl() + "/admin", "-w", words.toString(),
                    "-H", "Host: FUZZ.site.test", "-t", "1");
            assertEquals(0, code, err.toString());
            assertEquals(java.util.List.of("dev.site.test", "staging.site.test"),
                    server.received().stream().map(r -> r.header("Host")).sorted().toList());
        }
    }

    @Test
    void methodOptionAndRedirectFollowing() throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), "login\n");
        try (TestServer server = new TestServer()) {
            int code = run("-u", server.baseUrl() + "/FUZZ", "-w", words.toString(), "-X", "put", "-r");
            assertEquals(0, code, err.toString());
            assertEquals("PUT", server.received().get(0).method());
            assertTrue(out.toString().contains("Redirects: follow"), out.toString());
            // Followed /login -> /admin, so the shown status is the final 200, not 302.
            assertTrue(out.toString().lines().anyMatch(l -> l.startsWith("200") && l.endsWith("login")),
                    out.toString());
        }
    }

    @Test
    void keywordMissingEverywhereIsRejected() throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), "admin\n");
        int code = run("-u", "http://localhost/admin", "-w", words.toString(), "-H", "X-A: b");
        assertEquals(2, code);
        assertTrue(err.toString().contains("must appear in the URL, a header"), err.toString());
    }

    @Test
    void zeroTimeoutAndBadHeaderAreRejected() throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), "admin\n");
        assertEquals(2, run("-u", "http://localhost/FUZZ", "-w", words.toString(), "--timeout", "0"));
        assertEquals(2, run("-u", "http://localhost/FUZZ", "-w", words.toString(), "-H", "nocolon"));
        assertTrue(err.toString().contains("Name: value"), err.toString());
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
