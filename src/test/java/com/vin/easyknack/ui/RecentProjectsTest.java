package com.vin.easyknack.ui;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Path;
import java.util.UUID;
import java.util.prefs.Preferences;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecentProjectsTest {
    @TempDir Path directory;

    @Test void pathsDisambiguateAndPinsSurviveReopeningAndEviction() throws Exception {
        var preferences = Preferences.userRoot().node("/com/vin/easyknack/tests/" + UUID.randomUUID());
        try {
            var history = new RecentProjects(preferences);
            Path first = directory.resolve("First/project.knack");
            Path second = directory.resolve("Second/project.knack");
            history.opened(first);
            history.opened(second);
            history.opened(first.getParent().resolve("./project.knack"));
            var initial = history.entries();
            assertEquals(2, initial.size());
            assertEquals(first, initial.get(0).path());
            assertTrue(RecentProjects.label(initial.get(0), initial).contains(first.getParent().toString()));
            assertTrue(RecentProjects.label(initial.get(1), initial).contains(second.getParent().toString()));

            history.togglePin(second);
            for (int i = 0; i < 12; i++) history.opened(directory.resolve("other-" + i + ".knack"));
            var reopened = new RecentProjects(preferences);
            assertEquals(11, reopened.entries().size());
            assertEquals(new RecentProjects.Entry(second, true), reopened.entries().get(0));
            assertTrue(reopened.entries().stream().noneMatch(entry -> entry.path().equals(first)));
            reopened.togglePin(second);
            assertEquals(new RecentProjects.Entry(second, false), reopened.entries().get(0));
            reopened.remove(second);
            assertTrue(history.entries().stream().noneMatch(entry -> entry.path().equals(second)));
        } finally {
            preferences.removeNode();
        }
    }
}
