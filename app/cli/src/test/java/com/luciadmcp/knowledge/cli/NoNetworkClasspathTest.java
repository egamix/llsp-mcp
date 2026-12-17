package com.luciadmcp.knowledge.cli;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/**
 * AD-9: the server and ingest must not fetch anything at runtime (no downloads, no model pulls, no crawling).
 * This check fails when a dependency brings an outbound HTTP client, crawler, browser driver or model
 * downloader onto the {@code cli} runtime classpath. Web servers (Netty, Jetty) only accept connections and
 * are allowed. Actual behaviour is tested with the DNS egress guard ({@code IngestEgressTest},
 * {@code MvpConnectionTest.servingLooksUpNoHosts}); this check only catches a client library early.
 *
 * <p>jsoup is not banned: it is the offline HTML parser for Javadoc ingest, which parses local bytes and
 * never calls {@code Jsoup.connect} (Story 2.1).
 */
class NoNetworkClasspathTest {

    /** Lowercased jar-name fragments of outbound clients, crawlers, browser drivers and model downloaders. */
    private static final List<String> BANNED_FRAGMENTS = List.of(
            "httpclient", "httpcore", "httpasyncclient",
            "okhttp", "okio",
            "async-http-client", "asynchttpclient",
            "retrofit", "feign",
            "jetty-client", "http2-client", "websocket-client",
            "reactor-netty", "vertx-web-client", "ktor-client", "micronaut-http-client",
            "selenium", "htmlunit", "webdriver", "playwright",
            "crawler", "webmagic", "jaunt",
            "model-zoo", "huggingface");

    private static List<String> offenders(String classpath) {
        List<String> offenders = new ArrayList<>();
        for (String entry : classpath.split(File.pathSeparator)) {
            if (entry.isBlank()) {
                continue;
            }
            String name = new File(entry).getName().toLowerCase(Locale.ROOT);
            for (String banned : BANNED_FRAGMENTS) {
                if (name.contains(banned)) {
                    offenders.add(entry + " (matched '" + banned + "')");
                }
            }
        }
        return offenders;
    }

    @Test
    void noOutboundClientOrDownloaderOnClasspath() {
        List<String> offenders = offenders(System.getProperty("java.class.path", ""));
        assertTrue(offenders.isEmpty(),
                () -> "outbound client or downloader library on cli classpath (AD-9 violation): " + offenders);
    }

    @Test
    void serversPassAndClientsFail() {
        assertTrue(offenders(String.join(File.pathSeparator, List.of(
                "netty-codec-http-4.2.22.Final.jar", "micronaut-http-server-netty-5.2.30.jar",
                "jetty-server-12.1.14.jar"))).isEmpty());
        for (String forbidden : List.of("jetty-client-12.1.14.jar", "jetty-http2-client-12.1.14.jar",
                "httpclient5-5.4.jar", "okhttp-4.12.jar", "reactor-netty-http-1.2.jar",
                "micronaut-http-client-5.2.30.jar", "async-http-client-2.12.jar", "selenium-java-4.0.jar",
                "crawler-1.0.jar", "model-zoo-0.33.jar")) {
            assertTrue(!offenders(forbidden).isEmpty(), forbidden);
        }
    }
}
