package com.luciadmcp.knowledge.domain;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.luciadmcp.knowledge.domain.PreparationContext.*;

class PreparationContextTest {
    private static final String HASH="a".repeat(64);
    private static Unit unit(String path,Descriptor descriptor) {
        return new Unit(sourceId("2024.1",path),path,HASH,7,3,Kind.GUIDE,"",List.of(),List.of("guide-record"),Membership.UNASSIGNED,"",List.of(),List.of(),descriptor);
    }
    @Test void framedIdentityAndGuideDescriptorRemainSeparateFromRuntime() throws Exception {
        var md=java.security.MessageDigest.getInstance("SHA-256");
        for(String s:List.of("context-source/1","2024.1","guide/notes.txt")) {
            byte[] b=s.getBytes(java.nio.charset.StandardCharsets.UTF_8);md.update((b.length+":").getBytes(java.nio.charset.StandardCharsets.US_ASCII));md.update(b);
        }
        assertEquals("s-"+HexFormat.of().formatHex(md.digest()),sourceId("2024.1","guide/notes.txt"));
        var descriptor=new Descriptor(List.of("chapter","procedure"),2,4,"prerequisites",true);
        var u=unit("guide/notes.txt",descriptor);var c=PreparationContext.create("2024.1","guide-descriptor/1",HASH,HASH,List.of(u),List.of("PARTIAL_GUIDE"));
        assertEquals(u,c.evidence(new Evidence(u.id(),HASH,1,3,descriptor)));
        assertThrows(IllegalArgumentException.class,()->c.evidence(new Evidence(u.id(),HASH,1,4,descriptor)));
        assertThrows(IllegalArgumentException.class,()->c.evidence(new Evidence(u.id(),"b".repeat(64),1,1,descriptor)));
        assertThrows(IllegalArgumentException.class,()->c.evidence(new Evidence(u.id(),HASH,1,1,Descriptor.file())));
        assertThrows(IllegalArgumentException.class,()->new PreparationContext("context/99",c.sdkVersion(),c.profile(),HASH,HASH,c.inputDigest(),c.digest(),c.units(),c.issues()));
    }
    @Test void approvalBindingDoesNotOfferAuthorization() {
        var u=unit("guide/a.txt",Descriptor.file());var c=PreparationContext.create("2024.1","test/1",HASH,HASH,List.of(u),List.of());
        var e=new Evidence(u.id(),HASH,1,2,u.descriptor());
        var output=AnalysisPackage.create(c.digest(),new AnalysisPackage.Provider("offline","fixture",HASH),HASH,
                List.of(new AnalysisPackage.Claim("c1",AnalysisPackage.Classification.CONCEPT_CANDIDATE,"Concept","Candidate explanation",List.of(e),List.of())),List.of(),List.of());
        var copied=new AnalysisPackage.Approval("analysis-approval/1","claimed owner",output.digest(),c.digest(),output.evidenceDigest());
        assertDoesNotThrow(()->copied.validateBinding(output));
        assertTrue(Arrays.stream(AnalysisPackage.Approval.class.getMethods()).noneMatch(m->m.getName().toLowerCase().contains("authoriz")));
        assertThrows(IllegalArgumentException.class,()->new AnalysisPackage.Approval("analysis-approval/1","owner",HASH,c.digest(),output.evidenceDigest()).validateBinding(output));
    }
}
