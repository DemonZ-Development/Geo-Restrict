/*
 * GeoRestrict - High-performance geographic access control.
 * Copyright (C) 2026 Demonz Development (https://demonz.org)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package zip.linuxaddict.georestrict;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateCheckerTest {

    @Test
    void higherMajorIsNewer() {
        assertTrue(call("2.0.0", "3.0.0"));
        assertFalse(call("3.0.0", "2.0.0"));
    }

    @Test
    void higherMinorIsNewer() {
        assertTrue(call("1.9.0", "2.0.0"));
        assertTrue(call("2.0.9", "2.0.10"));
    }

    @Test
    void equalVersionsAreNotNewer() {
        assertFalse(call("2.0.0", "2.0.0"));
        assertFalse(call("2.0.0", "2.0"));
    }

    @Test
    void stripsLeadingVAndPreRelease() {
        assertTrue(call("2.0.0", "v3.0.0-rc.1"));
        assertTrue(call("2.0.0-beta.1", "2.0.0"));
        assertTrue(call("2.2.0-rc.2", "2.2.0-rc.10"));
        assertFalse(call("2.2.0-rc.10", "2.2.0-rc.2"));
        assertTrue(call("2.2.0-beta.1", "2.2.0-rc.1"));
        assertFalse(call("2.2.0", "2.2.0+build.1"));
    }

    @Test
    void parsesDemonZLatestVersion() {
        assertEquals("2.3.0", UpdateChecker.parseDemonZLatest(
            "{\"latest_version\":\"2.3.0\",\"has_update\":true}"));
        assertEquals("2.3.0", UpdateChecker.parseDemonZLatest(
            "{\"release\":{\"version\":\"2.3.0\"}}"));
        assertNull(UpdateChecker.parseDemonZLatest("{\"latest_version\":null}"));
        assertNull(UpdateChecker.parseDemonZLatest("not json"));
        assertNull(UpdateChecker.parseDemonZLatest(null));
    }

    @Test
    void newerOfPicksTheNewestCandidate() {
        assertEquals("2.3.0", UpdateChecker.newerOf("2.2.0", "2.3.0"));
        assertEquals("2.3.0", UpdateChecker.newerOf("2.3.0", "2.2.0"));
        assertEquals("2.3.0", UpdateChecker.newerOf(null, "2.3.0"));
        assertEquals("2.3.0", UpdateChecker.newerOf("2.3.0", null));
        assertNull(UpdateChecker.newerOf(null, null));
    }

    @Test
    void loadersJsonMatchesPlatformFamilies() {
        assertTrue(UpdateChecker.loadersJson("paper").contains("\"folia\""));
        assertEquals("[\"velocity\"]", UpdateChecker.loadersJson("velocity"));
        assertEquals("[\"fabric\"]", UpdateChecker.loadersJson("fabric"));
        assertEquals("[\"pumpkin\"]", UpdateChecker.loadersJson("pumpkin"));
    }

    @Test
    void invalidSourceModeFallsBackToAuto() throws Exception {
        UpdateChecker checker = new UpdateChecker("2.2.0", "georestrict", "paper", null, "bogus");
        var field = UpdateChecker.class.getDeclaredField("sourceMode");
        field.setAccessible(true);
        assertEquals("auto", field.get(checker));
    }

    private boolean call(String current, String remote) {
        return invoke(current, remote);
    }

    private static boolean invoke(String current, String remote) {
        try {
            var m = UpdateChecker.class.getDeclaredMethod("isNewer", String.class, String.class);
            m.setAccessible(true);
            return (boolean) m.invoke(null, remote, current);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
