package com.luciadmcp.knowledge.ingest.examples;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SampleJavaConfigurationReferencesTest {
    private static SampleJavaConfigurationReferences.Inspection inspect(String body) {
        return new SampleJavaConfigurationReferences().inspect(("package samples.app; import com.luciad.lucy.TLcyMain; "+body).getBytes(StandardCharsets.UTF_8));
    }
    @Test void parameterAndLocalBindingsWithholdFieldConstantsAndKeepPartialDiagnostics() {
        for(String method:new String[]{
                "void run(String FILE){TLcyMain.main(new String[0], \"-addons\",FILE);}",
                "void run(){String FILE=System.getProperty(\"file\");TLcyMain.main(new String[0],\"-addons\",FILE);}"}) {
            var r=inspect("class Main {static final String FILE=\"samples/never.xml\";"+method+"}");
            assertTrue(r.resources().isEmpty());assertTrue(r.problems().stream().anyMatch(p->p.reason().equals("NON_LITERAL_CONFIGURATION_RESOURCE")));
        }
        var constructor=inspect("class Main extends TLcyMain {static final String FILE=\"samples/never.xml\"; Main(String FILE){super(FILE);}}");
        assertTrue(constructor.resources().isEmpty());assertTrue(constructor.problems().stream().anyMatch(p->p.reason().equals("NON_LITERAL_CONFIGURATION_DEFAULT")));
        var namedDefault=inspect("class Main extends TLcyMain {static final String DEFAULT_ADD_ONS_FILE=\"samples/never.xml\"; Main(String DEFAULT_ADD_ONS_FILE){super(DEFAULT_ADD_ONS_FILE);}}");
        assertTrue(namedDefault.resources().isEmpty());assertFalse(namedDefault.problems().isEmpty());
        var definite=inspect("class Main {static final String FILE=\"samples/yes.xml\"; void run(){TLcyMain.main(new String[0],\"-addons\",FILE);}}");
        assertEquals("samples/yes.xml",definite.resources().getFirst().name());
    }
    @Test void unrelatedArrayBindingsBadIndexesAndOverwritesDoNotCreateResources() {
        for(String body:new String[]{
                "void setup(){String[] args=new String[2];args[0]=\"-addons\";args[0]=\"samples/never.xml\";} void run(String[] args){TLcyMain.main(args);}",
                "void run(String[] args){args[0]=\"-addons\";args[0]=\"samples/never.xml\";TLcyMain.main(args);}",
                "void run(String[] args){args[1]=\"-addons\";args[0]=\"samples/never.xml\";TLcyMain.main(args);}",
                "void run(String[] args){args[0]=\"-addons\";args[2]=\"samples/never.xml\";TLcyMain.main(args);}",
                "void run(String[] args){args[0]=\"-addons\";args[1]=\"samples/never.xml\";args[1]=System.getProperty(\"file\");TLcyMain.main(args);}",
                "void run(String[] args){args[0]=\"-addons\";args[1]=\"samples/never.xml\";args=new String[2];TLcyMain.main(args);}",
                "void run(String[] args){String[] other=new String[2];other[0]=\"-addons\";other[1]=\"samples/never.xml\";TLcyMain.main(args);}"})
            assertTrue(inspect("class Main {"+body+"}").resources().isEmpty(),body);
    }
    @Test void adjacentSameArraySlotsAndRealCopTailShapeRetainDefaults() {
        var fixed=inspect("class Main {void run(String[] args){args[0]=\"-addons\";args[1]=\"samples/root.xml\";TLcyMain.main(args);}}");
        assertEquals("samples/root.xml",fixed.resources().getFirst().name());
        var cop=inspect("class Main {public static void main(String[] aArgs){String[] new_args=new String[aArgs.length+2];System.arraycopy(aArgs,0,new_args,0,aArgs.length);new_args[new_args.length-2]=\"-addons\";new_args[new_args.length-1]=\"samples/cop/addons_cop_sample.xml\";samples.lucy.frontend.mapcentric.Main.main(new_args);}}");
        assertEquals("samples/cop/addons_cop_sample.xml",cop.resources().getFirst().name());
    }

    @Test void runtimeOwnerFieldsCannotBorrowAnotherTypesLiteralConstant() {
        var runtime=inspect("class Main {String FILE=System.getProperty(\"file\"); void run(){TLcyMain.main(new String[0],\"-addons\",FILE);}} class Helper {static final String FILE=\"samples/never.xml\";}");
        assertTrue(runtime.resources().isEmpty());assertTrue(runtime.problems().stream().anyMatch(p->p.reason().equals("NON_LITERAL_CONFIGURATION_RESOURCE")));
        var definite=inspect("class Main {static final String FILE=\"samples/yes.xml\"; void run(){TLcyMain.main(new String[0],\"-addons\",FILE);}} class Helper {static final String FILE=\"samples/never.xml\";}");
        assertEquals("samples/yes.xml",definite.resources().getFirst().name());
        var runtimeDefault=inspect("class Main extends TLcyMain {static final String DEFAULT_ADD_ONS_FILE=System.getProperty(\"file\");} class Helper {static final String DEFAULT_ADD_ONS_FILE=\"samples/never.xml\";}");
        assertTrue(runtimeDefault.resources().isEmpty());assertTrue(runtimeDefault.problems().stream().anyMatch(p->p.reason().equals("NON_LITERAL_CONFIGURATION_DEFAULT")));
    }

    @Test void initializerAndAnonymousOwnerBoundariesWithholdNamedTypeConstants() {
        for(String body:new String[]{
                "class Main {static final String FILE=\"samples/never.xml\"; static {String FILE=System.getProperty(\"file\");TLcyMain.main(new String[0],\"-addons\",FILE);}}",
                "class Main {static final String FILE=\"samples/never.xml\"; Object value=new Object(){String FILE=System.getProperty(\"file\"); void run(){TLcyMain.main(new String[0],\"-addons\",FILE);}};}"}) {
            var result=inspect(body);assertTrue(result.resources().isEmpty());
            assertTrue(result.problems().stream().anyMatch(p->p.reason().equals("NON_LITERAL_CONFIGURATION_RESOURCE")));
        }
    }
}
