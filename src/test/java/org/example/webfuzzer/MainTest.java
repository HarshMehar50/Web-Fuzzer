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
            assertTrue(output.contains("200"), output);
            assertTrue(output.contains("admin"), output);
            assertTrue(output.contains("404"), output);
            assertTrue(output.contains("Done: 2 requests, 0 errors"), output);
        }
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
