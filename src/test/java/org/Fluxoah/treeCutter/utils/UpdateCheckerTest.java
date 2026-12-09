package org.Fluxoah.treeCutter.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UpdateCheckerTest {

    @Test
    void stripsServerBuildMetadata() {
        assertEquals("26.3", UpdateChecker.normalizeMinecraftVersion("26.3.build.30"));
        assertEquals("26.3", UpdateChecker.normalizeMinecraftVersion("26.3.build.30-R0.1-SNAPSHOT"));
        assertEquals("26.3", UpdateChecker.normalizeMinecraftVersion("26.3+build.30"));
    }

    @Test
    void stripsBukkitVersionSuffixes() {
        assertEquals("1.21.11", UpdateChecker.normalizeMinecraftVersion("1.21.11-R0.1-SNAPSHOT"));
        assertEquals("26.3", UpdateChecker.normalizeMinecraftVersion("26.3-SNAPSHOT"));
    }

    @Test
    void keepsPlainVersions() {
        assertEquals("1.21.11", UpdateChecker.normalizeMinecraftVersion("1.21.11"));
        assertEquals("", UpdateChecker.normalizeMinecraftVersion(null));
        assertEquals("", UpdateChecker.normalizeMinecraftVersion("  "));
    }

    @Test
    void comparesVersionsNumerically() {
        assertEquals(1, UpdateChecker.compareVersions("3.1.2", "3.1.1"));
        assertEquals(-1, UpdateChecker.compareVersions("3.1.1", "3.1.2"));
        assertEquals(0, UpdateChecker.compareVersions("3.1.2", "3.1.2"));
        assertEquals(1, UpdateChecker.compareVersions("3.2", "3.1.9"));
    }
}
