package com.luciadmcp.knowledge.ingest.examples;

import com.github.javaparser.*;
import com.github.javaparser.ast.*;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.stmt.ExplicitConstructorInvocationStmt;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Syntax evidence only: no class loading, symbol solver, or execution. */
final class SampleJavaConfigurationReferences {
    record Resource(String name, String role, int line) {}
    record Problem(int line,String reason) {}
    record Inspection(List<Resource> resources, Set<String> types, Map<String,Set<String>> parents,List<Problem> problems) {}
    static final Set<String> FRONTENDS=Set.of("com.luciad.lucy.TLcyMain","samples.lucy.frontend.AFrontend","samples.lucy.frontend.mapcentric.Main");
    Inspection inspect(byte[] bytes) {return inspect(bytes,FRONTENDS);}
    Inspection inspect(byte[] bytes,Set<String> frontends) {
        var result=new JavaParser(new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21))
                .parse(new String(bytes,StandardCharsets.UTF_8));
        if(!result.isSuccessful() || result.getResult().isEmpty())return new Inspection(List.of(),Set.of(),Map.of(),List.of());
        var unit=result.getResult().get();var resources=new ArrayList<Resource>();var problems=new ArrayList<Problem>();var types=new TreeSet<String>();
        var constants=new HashMap<String,String>();var duplicateConstants=new HashSet<String>();
        for(var field:unit.findAll(FieldDeclaration.class))if(field.isStatic() && field.isFinal())for(var v:field.getVariables())
            v.getInitializer().filter(Expression::isStringLiteralExpr).ifPresent(e->{if(constants.putIfAbsent(v.getNameAsString(),e.asStringLiteralExpr().asString())!=null)duplicateConstants.add(v.getNameAsString());});
        duplicateConstants.forEach(constants::remove);
        // Constructor defaults are literal arguments or constants declared in this compilation unit.
        for(var invocation:unit.findAll(ExplicitConstructorInvocationStmt.class))if(frontendOwner(invocation,unit,frontends))for(var arg:invocation.getArguments()) {
            String value=literal(arg,constants);if(configuration(value))resources.add(new Resource(value,role(value),line(arg)));
        }
        // Recognized default fields are evidence even when passed through a local frontend constructor.
        for(var field:unit.findAll(FieldDeclaration.class))if(field.isStatic() && field.isFinal() && frontendOwner(field,unit,frontends))for(var v:field.getVariables()) {
            String value=constants.getOrDefault(v.getNameAsString(),"");
            if(Set.of("DEFAULT_ADD_ONS_FILE","DEFAULT_CONFIG_FILE").contains(v.getNameAsString())) {
                if(configuration(value))resources.add(new Resource(value,role(value),line(v)));
                else problems.add(new Problem(line(v),"NON_LITERAL_CONFIGURATION_DEFAULT"));
            }
        }
        // Literal launch options on the known Lucy launcher, not arbitrary method/string occurrences.
        for(var call:unit.findAll(MethodCallExpr.class))if(lucyLauncher(call,unit)) {
            for(int i=0;i+1<call.getArguments().size();i++) {
                String option=literal(call.getArgument(i),constants), value=literal(call.getArgument(i+1),constants);
                if(Set.of("-addons","-config").contains(option)) {
                    if(configuration(value))resources.add(new Resource(value,option.equals("-addons")?"addons":"config",line(call.getArgument(i+1))));
                    else problems.add(new Problem(line(call.getArgument(i+1)),"NON_LITERAL_CONFIGURATION_RESOURCE"));
                }
            }
        }
        // Literal -addons/-config option plus an adjacent literal array assignment, as in COP Main.
        var assignments=unit.findAll(AssignExpr.class);
        for(int i=0;i+1<assignments.size();i++) {
            var a=assignments.get(i);var b=assignments.get(i+1);String option=literal(a.getValue(),constants),value=literal(b.getValue(),constants);
            if(Set.of("-addons","-config").contains(option) && a.getTarget().isArrayAccessExpr() && b.getTarget().isArrayAccessExpr()
                    && a.getTarget().asArrayAccessExpr().getName().equals(b.getTarget().asArrayAccessExpr().getName()) && configuration(value)
                    && unit.findAll(MethodCallExpr.class).stream().anyMatch(call->lucyLauncher(call,unit) && call.getArguments().stream().anyMatch(arg->arg.equals(a.getTarget().asArrayAccessExpr().getName()))))
                resources.add(new Resource(value,option.equals("-addons")?"addons":"config",line(b)));
        }
        for(var t:unit.findAll(ClassOrInterfaceType.class)) {
            String name=qualify(t.getNameWithScope(),unit);if(name.startsWith("samples.")&&!shadowed(unit,"samples"))types.add(name);
        }
        for(var call:unit.findAll(MethodCallExpr.class))call.getScope().ifPresent(scope->{
            String name=scope.toString();
            if(name.startsWith("samples.") && !shadowed(unit,"samples"))types.add(name);
        });
        var parents=new TreeMap<String,Set<String>>();String pkg=unit.getPackageDeclaration().map(p->p.getNameAsString()+".").orElse("");
        for(var type:unit.findAll(ClassOrInterfaceDeclaration.class))if(type.isTopLevelType()) {
            var bases=new TreeSet<String>();for(var base:type.getExtendedTypes())bases.add(qualify(base.getNameWithScope(),unit));
            parents.put(pkg+type.getNameAsString(),bases);
        }
        return new Inspection(List.copyOf(new LinkedHashSet<>(resources)),types,parents,List.copyOf(problems));
    }
    private static boolean frontendOwner(Node node,CompilationUnit unit,Set<String> frontends) {
        var owner=node.findAncestor(ClassOrInterfaceDeclaration.class);
        if(owner.isEmpty()||!owner.get().isTopLevelType())return false;
        String name=unit.getPackageDeclaration().map(p->p.getNameAsString()+".").orElse("")+owner.get().getNameAsString();
        return frontends.contains(name)||owner.get().getExtendedTypes().stream().anyMatch(t->frontends.contains(qualify(t.getNameWithScope(),unit)));
    }
    private static boolean lucyLauncher(MethodCallExpr call,CompilationUnit unit) {
        if(!call.getNameAsString().equals("main")||call.getScope().isEmpty())return false;
        String scope=call.getScope().get().toString();String receiver=qualify(scope,unit);
        return !shadowed(unit,scope.split("\\.",2)[0]) && (receiver.equals("com.luciad.lucy.TLcyMain")
                || receiver.startsWith("samples.lucy.")&&receiver.endsWith(".Main"));
    }
    private static boolean shadowed(CompilationUnit unit,String name) {
        return unit.findAll(VariableDeclarator.class).stream().anyMatch(v->v.getNameAsString().equals(name))
                || unit.findAll(Parameter.class).stream().anyMatch(v->v.getNameAsString().equals(name))
                || unit.findAll(TypeDeclaration.class).stream().anyMatch(t->t.getNameAsString().equals(name));
    }
    private static String qualify(String name,CompilationUnit unit) {
        if(name.contains("."))return name;
        var explicit=unit.getImports().stream().filter(i->!i.isAsterisk()&&!i.isStatic()&&i.getName().getIdentifier().equals(name)).toList();
        if(explicit.size()==1)return explicit.getFirst().getNameAsString();
        if(!explicit.isEmpty())return "";
        // Same-package resolution is checked against admitted declarations by the caller.
        return unit.getPackageDeclaration().map(p->p.getNameAsString()+".").orElse("")+name;
    }
    private static String literal(Expression e,Map<String,String> constants) {
        return e.isStringLiteralExpr()?e.asStringLiteralExpr().asString():e.isNameExpr()?constants.getOrDefault(e.asNameExpr().getNameAsString(),""):"";
    }
    private static boolean configuration(String name) {return name.endsWith(".xml")||name.endsWith(".cfg")||name.endsWith(".properties");}
    private static String role(String name) {return name.endsWith(".xml")?"addons":"config";}
    private static int line(Node node) {return node.getBegin().map(p->p.line).orElse(1);}
}
