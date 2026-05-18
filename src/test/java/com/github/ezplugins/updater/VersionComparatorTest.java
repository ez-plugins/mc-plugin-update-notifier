package com.github.ezplugins.updater;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionComparatorTest {
    @Test
    void semverGreaterIsDetected() {
        assertTrue(VersionComparator.isNewer("1.2.3", "1.3.0"));
        assertFalse(VersionComparator.isNewer("2.0.0", "1.9.9"));
    }

    @Test
    void vPrefixIsNormalized() {
        assertTrue(VersionComparator.isNewer("v1.0.0", "1.0.1"));
        assertFalse(VersionComparator.isNewer("1.0.1", "v1.0.1"));
    }

    @Test
    void prereleaseSemverComparedCorrectly() {
        assertTrue(VersionComparator.isNewer("1.0.0-beta.1", "1.0.0"));
        assertTrue(VersionComparator.isNewer("1.0.0-alpha.1", "1.0.0-alpha.2"));
    }

    @Test
    void nonSemverFallbackWorks() {
        assertTrue(VersionComparator.isNewer("build-12", "build-13"));
        assertFalse(VersionComparator.isNewer("snapshot-z", "snapshot-a"));
    }
}
