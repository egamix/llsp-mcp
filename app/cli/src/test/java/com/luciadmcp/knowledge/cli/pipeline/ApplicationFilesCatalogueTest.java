package com.luciadmcp.knowledge.cli.pipeline;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.luciadmcp.knowledge.cli.preparation.ContextSnapshotStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;

/**
 * The application files computed from the frozen context of the local samples equal the sample catalogue
 * (Work Item 5.9, part F acceptance). Runs only where {@code local/analysis/context} and the catalogue exist.
 */
class ApplicationFilesCatalogueTest {
    private static final Path ROOT = Path.of("").toAbsolutePath().getParent().getParent();
    private static final Path CATALOGUE = ROOT.resolve("_bmad-output/implementation-artifacts/analysis/lightspeed-2024.0.07-catalogue/catalogue.json");
    private static final Path CONTEXT = ROOT.resolve("local/analysis/context/b4b63ab099ced39c89dab1d796f23e53540786a4c58278d5e2c0d2a57b22127e");

    private static String extraSample(Set<String> set) { return set.stream().limit(2).toList().toString(); }

    @Test void filesEqualTheCatalogueForEveryApplication() throws Exception {
        assumeTrue(Files.isRegularFile(CATALOGUE) && Files.isDirectory(CONTEXT), "local samples context not present");
        JsonNode catalogue = new ObjectMapper().readTree(CATALOGUE.toFile());
        var pathOf = new HashMap<String, String>();
        var ownership = new HashMap<String, String>();
        for (var source : catalogue.get("sources")) { pathOf.put(source.get("sourceId").asText(), source.get("path").asText()); ownership.put(source.get("path").asText(), source.get("launcherOwnership").asText()); }
        var units = ContextSnapshotStore.open(CONTEXT).context().units();
        var byLauncher = new LinkedHashMap<String, String>();
        var groups = new ArrayList<JsonNode>();
        for (var group : catalogue.get("groups")) if (group.get("kind").asText().equals("APPLICATION")) { groups.add(group); byLauncher.put(group.get("entryPoints").get(0).asText(), group.get("id").asText()); }
        assertEquals(218, groups.size());
        var computed = new HashMap<String, ApplicationFiles.Application>();
        for (var application : ApplicationFiles.of(units, byLauncher)) computed.put(application.card(), application);
        assertEquals(218, computed.size());
        var everyFile = new HashSet<String>();
        int mismatches = 0, largest = 0;
        var sizes = new ArrayList<Integer>();
        for (var group : groups) {
            var application = computed.get(group.get("id").asText());
            var launcher = "src/" + group.get("entryPoints").get(0).asText().replace('.', '/') + ".java";
            var own = new TreeSet<String>();
            var reused = new TreeSet<String>();
            for (var id : group.get("exclusiveMemberSourceIds")) own.add(pathOf.get(id.asText()));
            for (var id : group.get("reusedMemberSourceIds")) reused.add(pathOf.get(id.asText()));
            own.remove(launcher);
            reused.remove(launcher);
            var launchers = new TreeSet<String>();
            var actualOwn = new TreeSet<String>();
            var actualReused = new TreeSet<String>();
            for (var file : application.files()) {
                String path = "src/" + file.path();
                everyFile.add(path);
                switch (file.role()) { case LAUNCHER -> launchers.add(path); case OWN -> actualOwn.add(path); case REUSED -> actualReused.add(path); }
            }
            if (!launchers.equals(Set.of(launcher)) || !own.equals(actualOwn) || !reused.equals(actualReused)) {
                mismatches++;
                var missingOwn = new TreeSet<>(own); missingOwn.removeAll(actualOwn);
                var extraOwn = new TreeSet<>(actualOwn); extraOwn.removeAll(own);
                var missingReused = new TreeSet<>(reused); missingReused.removeAll(actualReused);
                var extraReused = new TreeSet<>(actualReused); extraReused.removeAll(reused);
                System.out.println("MISMATCH " + launcher + " launchers=" + launchers + " missingOwn=" + missingOwn.size() + extraSample(missingOwn) + " extraOwn=" + extraOwn.size() + extraSample(extraOwn)
                        + " missingReused=" + missingReused.size() + " extraReused=" + extraReused.size());
            }
            sizes.add(application.files().size());
            // Outline size: path, 16-character record ID, role and a summary of at most 120 characters per file, folders by count.
            int bytes = 0;
            for (var file : application.files()) bytes += file.path().length() + 16 + file.role().name().length() + 120 + 50;
            for (var folder : application.sharedFolders().keySet()) bytes += folder.length() + 30;
            largest = Math.max(largest, bytes);
        }
        System.out.println("applications 218, mismatches " + mismatches + ", largest outline estimate " + largest + " bytes, files per application max " + Collections.max(sizes));
        assertEquals(0, mismatches);
        assertTrue(everyFile.stream().noneMatch(f -> "UNASSIGNED".equals(ownership.get(f))), "unassigned files belong to no application");
    }
}
