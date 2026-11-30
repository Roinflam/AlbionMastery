package com.flameforge.albionmastery.weapon.source;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SourceVersionTest {

    private static String strip(String raw) {
        return String.valueOf(SourceVersion.Format.STRIP_GAME_PREFIX.extract(raw));
    }

    private static String leading(String raw) {
        return String.valueOf(SourceVersion.Format.LEADING_NUMBERS.extract(raw));
    }

    private static String tacz(String raw) {
        return String.valueOf(SourceVersion.Format.EMBEDDED_UPSTREAM_OR_LEADING.extract(raw));
    }

    @Test
    void ironsDropsGamePrefix() {
        assertEquals("3.4.0.1", strip("1.20.1-3.4.0.1"));
        assertEquals("3.8.10", strip("1.21-3.8.10"));
        assertEquals("3.8.0", strip("1.21.1-3.8.0"));
        assertEquals("3.11.0", strip("1.21.1-3.11.0"));
        assertEquals("3.16.2", strip("1.20.1-3.16.2"));
        assertEquals("4.12.7", strip("4.12.7"));
    }

    @Test
    void ironsOrderIgnoresGamePrefix() {
        // FML 的 Maven 规则在这一对上排反了
        SourceVersion a = SourceVersion.Format.STRIP_GAME_PREFIX.extract("1.21-3.8.10");
        SourceVersion b = SourceVersion.Format.STRIP_GAME_PREFIX.extract("1.21.1-3.8.0");
        assertTrue(a.compareTo(b) > 0);
    }

    @Test
    void ironsArtificePrefix() {
        assertEquals("1.0.1.1", strip("1.21.1-1.0.1.1"));
        assertEquals("1.1.1", strip("1.20.1-1.1.1"));
    }

    @Test
    void slashBladeDropsGameSuffix() {
        assertEquals("1.8.62", leading("1.8.62"));
        assertEquals("2.0.2", leading("2.0.2-1.21.1"));
        assertEquals("1.9.65", leading("1.9.65"));
    }

    @Test
    void taczHotfixSuffixes() {
        assertEquals("1.1.4", tacz("1.1.4-hotfix"));
        assertEquals("1.1.8", tacz("1.1.8-hotfix2"));
        assertEquals("1.2.0", tacz("1.2.0-hotfix"));
        assertEquals("1.1.8", tacz("1.1.8-hotfix-r7"));
        assertEquals("1.1.7", tacz("1.1.7-hotfix2"));
    }

    @Test
    void taczRefabricatedUsesEmbeddedUpstream() {
        assertEquals("1.2.0", tacz("1.0.1-forge1.2.0-hotfix+mc1.20.1"));
        assertEquals("1.2.0", tacz("1.0.1-neo1.2.0-hotfix+mc1.21.1"));
    }

    @Test
    void taczPrefixIsNotMistakenForGameVersion() {
        assertEquals("1.1.4", strip("1.1.4-hotfix"));
    }

    @Test
    void unreadable() {
        assertNull(SourceVersion.Format.LEADING_NUMBERS.extract("${file.jarVersion}"));
        assertNull(SourceVersion.Format.STRIP_GAME_PREFIX.extract("dev"));
    }

    @Test
    void missingSegmentsCountAsZero() {
        assertEquals(0, SourceVersion.of("1.1").compareTo(SourceVersion.of("1.1.0")));
        assertEquals(SourceVersion.of("1.1"), SourceVersion.of("1.1.0.0"));
        assertTrue(SourceVersion.of("1.1.4").compareTo(SourceVersion.of("1.1")) > 0);
        assertTrue(SourceVersion.of("1.10").compareTo(SourceVersion.of("1.9")) > 0);
    }

    @Test
    void within() {
        SourceVersion v = SourceVersion.of("1.2.0");
        assertTrue(v.within(SourceVersion.of("1.1.4"), SourceVersion.of("1.3")));
        assertTrue(v.within(SourceVersion.of("1.2"), null));
        assertTrue(!v.within(null, SourceVersion.of("1.2")));
    }
}
