package com.vin.easyknack.ui;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

/** Persistent project history shared by the startup screen and File menu. */
final class RecentProjects {
    private static final int RECENT_LIMIT = 10;
    record Entry(Path path, boolean pinned) {
        String name() { return path.getFileName().toString(); }
    }

    private final Preferences preferences;

    RecentProjects() {
        this(Preferences.userRoot().node("/com/vin/easyknack/ui/recentProjects"));
    }

    RecentProjects(Preferences preferences) {
        this.preferences = preferences;
    }

    List<Entry> entries() {
        var entries = new ArrayList<Entry>();
        for (int i = 0; i < preferences.getInt("count", 0); i++) {
            String value = preferences.get("project." + i, "");
            if (value.length() < 2) continue;
            try {
                Path path = Path.of(value.substring(1));
                if (path.isAbsolute() && path.getFileName() != null)
                    entries.add(new Entry(path, value.charAt(0) == '+'));
            } catch (InvalidPathException ignored) {
                // A path from a previous installation may no longer be valid.
            }
        }
        return List.copyOf(entries);
    }

    static String label(Entry entry, List<Entry> entries) {
        boolean duplicate = entries.stream().anyMatch(other -> !other.path().equals(entry.path())
                && other.name().equalsIgnoreCase(entry.name()));
        return duplicate ? entry.name() + " — " + entry.path().getParent() : entry.name();
    }

    void opened(Path path) {
        path = path.toAbsolutePath().normalize();
        if (path.getFileName() == null || path.toString().length() >= Preferences.MAX_VALUE_LENGTH) return;
        var entries = new ArrayList<>(entries());
        var old = find(entries, path);
        if (old != null && old.pinned()) return;
        entries.remove(old);
        entries.add(0, new Entry(path, false));
        write(entries);
    }

    void togglePin(Path path) {
        var entries = new ArrayList<>(entries());
        var old = find(entries, path);
        if (old == null) return;
        entries.remove(old);
        entries.add(0, new Entry(path, !old.pinned()));
        write(entries);
    }

    void remove(Path path) {
        var entries = new ArrayList<>(entries());
        if (entries.remove(find(entries, path))) write(entries);
    }

    private static Entry find(List<Entry> entries, Path path) {
        return entries.stream().filter(entry -> entry.path().equals(path)).findFirst().orElse(null);
    }

    private void write(List<Entry> entries) {
        var ordered = new ArrayList<Entry>();
        entries.stream().filter(Entry::pinned).forEach(ordered::add);
        entries.stream().filter(entry -> !entry.pinned()).limit(RECENT_LIMIT).forEach(ordered::add);
        int previous = preferences.getInt("count", 0);
        for (int i = 0; i < ordered.size(); i++) {
            Entry entry = ordered.get(i);
            preferences.put("project." + i, (entry.pinned() ? "+" : "-") + entry.path());
        }
        for (int i = ordered.size(); i < previous; i++) preferences.remove("project." + i);
        preferences.putInt("count", ordered.size());
    }
}
