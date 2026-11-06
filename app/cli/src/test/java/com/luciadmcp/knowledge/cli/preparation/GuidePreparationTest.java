package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.cli.CliMain;
import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.ingest.examples.ContextPreparationService;
import com.luciadmcp.knowledge.ingest.examples.SampleContextExtractor;
import com.luciadmcp.knowledge.ingest.guides.GuideContextExtractor;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Story 3.9: converted decks and allowlisted HTML articles enter the same bundle as the samples. */
class GuidePreparationTest {
    @TempDir Path temp;

    @Test void samplesAndGuidesShareOneBundleWithoutChangingSampleGrouping() throws Exception {
        Path samples=RubricSupport.rubric().resolve("samples"),guides=RubricSupport.rubric().resolve("guides");
        var combined=RubricSupport.prepare(temp.resolve("contexts"));
        var layout=ContextSnapshotStore.read(RubricSupport.rubric().resolve("layout.json"),SampleContextExtractor.Layout.class,PreparationContext.MAX_BYTES);
        var samplesOnly=(ContextSnapshotStore)new ContextPreparationService().prepare(samples,RubricSupport.SDK,layout,ContextSnapshotStore.writer(temp.resolve("samples-only"),samples));
        var guidesOnly=new GuideContextPreparationService().prepare(guides,RubricSupport.SDK,temp.resolve("guides-only"));

        // Every sample unit keeps its identity, hash and membership; guides are added as UNASSIGNED GUIDE units.
        var units=new ArrayList<>(samplesOnly.context().units());units.addAll(guidesOnly.context().units());
        units.sort(Comparator.comparing(PreparationContext.Unit::id));
        assertEquals(units,combined.context().units());
        assertEquals(samplesOnly.context().profile()+"+"+guidesOnly.context().profile(),combined.context().profile());
        assertEquals(ContentHashes.digest(GuideContextPreparationService.COMBINED_RECIPE_DOMAIN,List.of(samplesOnly.context().recipeDigest(),guidesOnly.context().recipeDigest())),
                combined.context().recipeDigest());
        var guideUnits=combined.context().units().stream().filter(u->u.kind()==PreparationContext.Kind.GUIDE).toList();
        assertEquals(List.of("layers-deck.md","styling-article.html"),guideUnits.stream().map(PreparationContext.Unit::path).sorted().toList());
        assertTrue(guideUnits.stream().allMatch(u->u.membership()==PreparationContext.Membership.UNASSIGNED && u.descriptor().equals(PreparationContext.Descriptor.file())));
        assertEquals("SHARED",RubricSupport.unit(combined,"helpers/ViewSupport.java").membership().name());

        // Section context comes from the retained bytes only: deck slides/notes and HTML article sections.
        var html=new GuideContextExtractor().sections(combined,RubricSupport.unit(combined,"styling-article.html").id(),PreparationContext.MAX_READ_BYTES);
        assertEquals(List.of("Styling demo layers","Styling demo layers > Icon styles","Styling demo layers > Line styles"),
                html.sections().stream().map(s->s.payload().sections().getFirst().title()).toList());
        var deck=new GuideContextExtractor().sections(combined,RubricSupport.unit(combined,"layers-deck.md").id(),PreparationContext.MAX_READ_BYTES);
        assertTrue(deck.failures().isEmpty(),deck.failures().toString());
        assertEquals("layers.pptx",deck.sections().getFirst().record().locator().original().orElseThrow().relativePath());

        // Replay is identical; Markdown-only guide bundles keep the 9.2 recipe identity.
        assertEquals(combined.context(),RubricSupport.prepare(temp.resolve("contexts")).context());
        Path markdownOnly=Files.createDirectories(temp.resolve("markdown"));
        Files.copy(guides.resolve("layers-deck.md"),markdownOnly.resolve("layers-deck.md"));Files.writeString(markdownOnly.resolve("guides-allowlist.txt"),"*.md\n*.html\n");
        assertEquals(ContentHashes.digest("guide-context-recipe/1",List.of("markdown/2","source-extraction-only")),
                new GuideContextPreparationService().prepare(markdownOnly,"1",temp.resolve("md-contexts")).context().recipeDigest());
        assertNotEquals(guidesOnly.context().recipeDigest(),ContentHashes.digest("guide-context-recipe/1",List.of("markdown/2","source-extraction-only")));
    }

    @Test void cliAcceptsGuidesAloneOrWithSamplesAndRejectsInvalidCombinations() throws Exception {
        Path guides=RubricSupport.rubric().resolve("guides");
        var out=new ByteArrayOutputStream();
        assertEquals(0,CliMain.run(new String[]{"prepare-context","--guides",guides.toString(),"--out",temp.resolve("g").toString(),"--sdk-version","1"},new PrintStream(out),System.err));
        var store=ContextSnapshotStore.open(Path.of(out.toString().strip()));
        assertTrue(store.context().units().stream().allMatch(u->u.kind()==PreparationContext.Kind.GUIDE));
        for(String[] bad:List.of(new String[]{"prepare-context","--out",temp.resolve("x").toString(),"--sdk-version","1"},
                new String[]{"prepare-context","--guides",guides.toString(),"--layout",RubricSupport.rubric().resolve("layout.json").toString(),"--out",temp.resolve("x").toString(),"--sdk-version","1"},
                new String[]{"prepare-context","--guides",guides.toString(),"--guides",guides.toString(),"--out",temp.resolve("x").toString(),"--sdk-version","1"})) {
            assertEquals(2,CliMain.run(bad,new PrintStream(new ByteArrayOutputStream()),new PrintStream(new ByteArrayOutputStream())));
        }
        // Output inside the guide input is rejected before writing.
        Path copy=Files.createDirectories(temp.resolve("copy"));CheckAnalysisCommandTest.copyTree(guides,copy);
        assertEquals(2,CliMain.run(new String[]{"prepare-context","--samples",RubricSupport.rubric().resolve("samples").toString(),"--guides",copy.toString(),
                "--layout",RubricSupport.rubric().resolve("layout.json").toString(),"--out",copy.resolve("out").toString(),"--sdk-version","1"},
                new PrintStream(new ByteArrayOutputStream()),new PrintStream(new ByteArrayOutputStream())));
        assertFalse(Files.exists(copy.resolve("out")));
    }
}
