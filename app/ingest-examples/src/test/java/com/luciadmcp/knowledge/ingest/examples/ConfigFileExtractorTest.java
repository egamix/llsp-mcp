package com.luciadmcp.knowledge.ingest.examples;

import com.luciadmcp.knowledge.domain.*;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ConfigFileExtractorTest {
    static final String ADDONS = """
        <addonConfiguration>
          <addons>
            <addon>
              <priority>data_producer</priority>
              <name>Line Of Sight</name>
              <class>com.luciad.lucy.addons.tea.lineofsight.TLcyLOSAddOn</class>
              <configFile>lucy/tea/lineofsight/TLcyLOSAddOn.cfg</configFile>
            </addon>
            <addon>
              <class>com.luciad.lucy.addons.tea.lineofsight.TLcyLOSAddOn</class>
              <class>samples.lucy.cop.CopAddOn</class>
            </addon>
          </addons>
        </addonConfiguration>
        """;

    private final ConfigFileExtractor extractor = new ConfigFileExtractor();

    @Test void storesTheWholeFileAsOneExampleCitingItsInstallPath() {
        var result = extractor.extract("2024.0", "config/lucy/addons_data.xml", ADDONS.getBytes(StandardCharsets.UTF_8));
        assertTrue(result.issues().isEmpty());
        var example = result.example().orElseThrow();
        assertEquals(KnowledgeRecord.RecordType.EXAMPLE, example.record().recordType());
        assertEquals("config/lucy/addons_data.xml", example.record().locator().relativePath());
        var section = example.payload().sections().getFirst();
        assertEquals("config/lucy/addons_data.xml", section.title());
        assertTrue(section.blocks().stream().anyMatch(b -> b.text().equals(ADDONS)), "text kept verbatim");
        assertTrue(section.blocks().getFirst().text().startsWith("Lucy add-ons file addons_data: "), "base name on its own");
    }

    @Test void eachLuciadClassNamedInTheFileIsOneTypeUsageAtItsFirstLine() {
        var usages = extractor.extract("2024.0", "config/lucy/addons_data.xml", ADDONS.getBytes(StandardCharsets.UTF_8))
                .example().orElseThrow().usages();
        assertEquals(List.of("com.luciad.lucy.addons.tea.lineofsight.TLcyLOSAddOn"), usages.stream().map(JavaExampleExtractor.Usage::typeName).toList());
        assertEquals(6, usages.getFirst().line());
        assertEquals(JavaExampleExtractor.UsageKind.TYPE, usages.getFirst().kind());
    }

    @Test void cfgKeysAndNestedClassNamesAreRead() {
        String cfg = "includeConfig=lucy/workspace/workspace_addon.cfg\n"
                + "TLcyLOSAddOn.formatClass=com.luciad.lucy.format.TLcyFoo$Inner\n";
        var example = extractor.extract("2024.0", "config/lucy/x.cfg", cfg.getBytes(StandardCharsets.UTF_8)).example().orElseThrow();
        assertEquals(List.of("com.luciad.lucy.format.TLcyFoo.Inner"), example.usages().stream().map(JavaExampleExtractor.Usage::typeName).toList());
        assertTrue(example.payload().sections().getFirst().blocks().getFirst().text().startsWith("Lucy configuration file"));
    }

    @Test void propertiesInLatin1AreDecoded() {
        byte[] bytes = "name=Café\n".getBytes(StandardCharsets.ISO_8859_1);
        var example = extractor.extract("2024.0", "config/samples/a.properties", bytes).example().orElseThrow();
        assertTrue(example.payload().sections().getFirst().blocks().getLast().text().contains("Café"));
    }

    @Test void binaryLargeAndEmptyFilesAreNotStored() {
        assertTrue(extractor.extract("2024.0", "a.xml", new byte[] {'<', 0, '>'}).example().isEmpty());
        assertFalse(extractor.extract("2024.0", "a.xml", new byte[] {'<', 0, '>'}).issues().isEmpty());
        assertTrue(extractor.extract("2024.0", "big.xml", new byte[ConfigFileExtractor.MAX_BYTES + 1]).example().isEmpty());
        var empty = extractor.extract("2024.0", "empty.cfg", "  \n".getBytes(StandardCharsets.UTF_8));
        assertTrue(empty.example().isEmpty());
        assertTrue(empty.issues().isEmpty());
    }

    @Test void theIdDependsOnThePathAndDiffersFromJavaExampleIds() {
        byte[] bytes = "a=b\n".getBytes(StandardCharsets.UTF_8);
        String a = extractor.extract("2024.0", "config/a.cfg", bytes).example().orElseThrow().record().id();
        String b = extractor.extract("2024.0", "config/b.cfg", bytes).example().orElseThrow().record().id();
        assertNotEquals(a, b);
        assertNotEquals(KnowledgeRecord.exampleId("2024.0", "config/a.cfg", "", ""), a);
    }
}
