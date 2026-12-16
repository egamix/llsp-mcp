package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.domain.PreparationContext;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The files of each sample application, from the frozen analysis context alone (Work Item 5.9, part F); nothing is
 * regrouped. A card's launcher is its entry point. Its own files are the Java files of {@code APPLICATION}
 * membership that belong to the same frozen application as the launcher ({@code Unit.application}, the ownership the
 * sample catalogue keeps; a file's entry hints can name several launchers, so they do not decide). A launcher that is
 * itself a shared file reuses its launch package: the shared Java files of exactly that package. Shared helper files the application uses, directly or through other helpers, are only counted by folder.
 */
final class ApplicationFiles {
    private ApplicationFiles() {}

    enum Role { LAUNCHER, OWN, REUSED }

    /** Evidence prefix of a link that records a shared folder instead of a file. */
    static final String SHARED_FOLDER = "SHARED_FOLDER";

    record File(String path, Role role) {}

    /** @param sharedFolders folder with a trailing slash to the number of shared helper files in it */
    record Application(String card, String launcher, List<File> files, Map<String, Integer> sharedFolders) {}

    /** The applications of the cards in {@code byLauncher} (launcher class name to card record ID), in card order. */
    static List<Application> of(List<PreparationContext.Unit> units, Map<String, String> byLauncher) {
        var byPath = new HashMap<String, PreparationContext.Unit>();
        var byId = new HashMap<String, PreparationContext.Unit>();
        for (var unit : units) {
            if (unit.kind() != PreparationContext.Kind.JAVA) continue;
            byPath.put(path(unit), unit);
            byId.put(unit.id(), unit);
        }
        var result = new ArrayList<Application>();
        for (var launcher : new java.util.TreeSet<>(byLauncher.keySet())) {
            var entry = byPath.get(launcher.replace('.', '/') + ".java");
            if (entry == null) continue;
            var files = new LinkedHashMap<String, Role>();
            for (var unit : units) {
                if (unit.kind() != PreparationContext.Kind.JAVA) continue;
                boolean own = entry.membership() == PreparationContext.Membership.APPLICATION && unit.membership() == PreparationContext.Membership.APPLICATION
                        && unit.application().equals(entry.application());
                boolean reused = entry.membership() == PreparationContext.Membership.SHARED && unit.membership() == PreparationContext.Membership.SHARED
                        && unit.packageName().equals(entry.packageName());
                if (own) files.put(path(unit), Role.OWN);
                else if (reused) files.put(path(unit), Role.REUSED);
            }
            files.put(path(entry), Role.LAUNCHER);
            var sorted = new TreeMap<>(files);
            var list = new ArrayList<File>();
            sorted.forEach((path, role) -> list.add(new File(path, role)));
            result.add(new Application(byLauncher.get(launcher), launcher, list, sharedFolders(entry, files.keySet(), byPath, byId)));
        }
        return result;
    }

    /** Shared helper files reached from the application's files through {@code sharedSourceIds}, counted by folder. */
    private static Map<String, Integer> sharedFolders(PreparationContext.Unit entry, java.util.Set<String> members,
            Map<String, PreparationContext.Unit> byPath, Map<String, PreparationContext.Unit> byId) {
        var seen = new HashSet<String>();
        var queue = new ArrayDeque<PreparationContext.Unit>();
        for (String path : members) {
            var unit = byPath.get(path);
            if (unit != null) queue.add(unit);
        }
        var counts = new TreeMap<String, Integer>();
        var own = new HashSet<>(members);
        while (!queue.isEmpty()) {
            for (String id : queue.remove().sharedSourceIds()) {
                var shared = byId.get(id);
                if (shared == null || own.contains(path(shared)) || !seen.add(id)) continue;
                queue.add(shared);
                String path = path(shared);
                counts.merge(path.substring(0, path.lastIndexOf('/') + 1), 1, Integer::sum);
            }
        }
        return counts;
    }

    /** The unit's path as the example records have it: without the leading {@code src/}. */
    static String path(PreparationContext.Unit unit) {
        return unit.path().startsWith("src/") ? unit.path().substring(4) : unit.path();
    }

    /** The top-level type of a source file, by the Java file naming rule: {@code samples/a/B.java} is {@code samples.a.B}. */
    static String typeName(String path) {
        return path.replaceFirst("\\.java$", "").replace('/', '.');
    }
}
