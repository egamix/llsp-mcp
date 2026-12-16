package com.luciadmcp.knowledge.cli.pipeline;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.domain.PreparationContext;
import com.luciadmcp.knowledge.domain.PreparationContext.Membership;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Which files belong to a sample application (Work Item 5.9, part F). */
class ApplicationFilesTest {
    private static final String HASH = "a".repeat(64);

    private static PreparationContext.Unit unit(String path, String pkg, Membership membership, List<String> hints, List<String> shared) {
        return new PreparationContext.Unit("id:" + path, path, HASH, 10, 1, PreparationContext.Kind.JAVA, pkg, List.of(), List.of(), membership,
                membership == Membership.APPLICATION ? "app:" + hints.stream().findFirst().orElse("") : "", shared, hints, PreparationContext.Descriptor.file());
    }
    private static List<ApplicationFiles.File> files(List<ApplicationFiles.Application> apps, String card) {
        return apps.stream().filter(a -> a.card().equals(card)).findFirst().orElseThrow().files();
    }

    @Test void launcherOwnAndReusedFilesAreFoundAndOthersAreNot() {
        var units = List.of(
                unit("src/samples/a/Main.java", "samples.a", Membership.APPLICATION, List.of("samples.a.Main"), List.of("id:src/samples/common/Util.java")),
                unit("src/samples/a/Helper.java", "samples.a", Membership.APPLICATION, List.of("samples.a.Main"), List.of()),
                unit("src/samples/a/model/Model.java", "samples.a.model", Membership.APPLICATION, List.of("samples.a.Main"), List.of("id:src/samples/common/Util.java", "id:src/samples/common/deep/Deep.java")),
                unit("src/samples/other/Other.java", "samples.other", Membership.APPLICATION, List.of("samples.other.Main"), List.of()),
                unit("src/samples/common/Util.java", "samples.common", Membership.SHARED, List.of(), List.of("id:src/samples/common/deep/Deep.java")),
                unit("src/samples/common/deep/Deep.java", "samples.common.deep", Membership.SHARED, List.of(), List.of()),
                unit("src/samples/lost/Lost.java", "samples.lost", Membership.UNASSIGNED, List.of(), List.of()),
                // A launcher that is itself a shared file reuses the shared files of its launch package only.
                unit("src/samples/s/Entry.java", "samples.s", Membership.SHARED, List.of(), List.of()),
                unit("src/samples/s/Peer.java", "samples.s", Membership.SHARED, List.of(), List.of()),
                unit("src/samples/s/Unassigned.java", "samples.s", Membership.UNASSIGNED, List.of(), List.of()),
                unit("src/samples/s/Own.java", "samples.s", Membership.APPLICATION, List.of("samples.other.Main"), List.of()));
        var apps = ApplicationFiles.of(units, Map.of("samples.a.Main", "card-a", "samples.s.Entry", "card-s"));
        assertEquals(List.of(new ApplicationFiles.File("samples/a/Helper.java", ApplicationFiles.Role.OWN),
                new ApplicationFiles.File("samples/a/Main.java", ApplicationFiles.Role.LAUNCHER),
                new ApplicationFiles.File("samples/a/model/Model.java", ApplicationFiles.Role.OWN)), files(apps, "card-a"));
        assertEquals(List.of(new ApplicationFiles.File("samples/s/Entry.java", ApplicationFiles.Role.LAUNCHER),
                new ApplicationFiles.File("samples/s/Peer.java", ApplicationFiles.Role.REUSED)), files(apps, "card-s"));
        // Shared helpers are counted by folder, directly and through other helpers, and never as files of the application.
        var folders = apps.stream().filter(a -> a.card().equals("card-a")).findFirst().orElseThrow().sharedFolders();
        assertEquals(Map.of("samples/common/", 1, "samples/common/deep/", 1), folders);
        assertEquals(Map.of(), apps.stream().filter(a -> a.card().equals("card-s")).findFirst().orElseThrow().sharedFolders());
    }

    @Test void aFileInTwoApplicationsAppearsInBothAndALauncherWithoutAUnitGivesNothing() {
        var units = List.of(
                unit("src/samples/s/Entry.java", "samples.s", Membership.SHARED, List.of(), List.of()),
                unit("src/samples/s/Entry2.java", "samples.s", Membership.SHARED, List.of(), List.of()));
        var apps = ApplicationFiles.of(units, Map.of("samples.s.Entry", "one", "samples.s.Entry2", "two", "samples.missing.Main", "three"));
        assertEquals(2, apps.size());
        assertEquals(2, files(apps, "one").size());
        assertEquals(2, files(apps, "two").size());
        assertEquals(ApplicationFiles.Role.LAUNCHER, files(apps, "two").get(1).role());
    }

    @Test void typeNameFollowsThePath() {
        assertEquals("samples.a.B", ApplicationFiles.typeName("samples/a/B.java"));
    }
}
