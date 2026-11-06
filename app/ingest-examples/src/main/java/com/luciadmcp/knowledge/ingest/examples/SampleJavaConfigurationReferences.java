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
    record Inspection(List<Resource> resources, Set<String> types, Map<String,Set<String>> parents) {}
    Inspection inspect(byte[] bytes) {
        var result=new JavaParser(new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21))
                .parse(new String(bytes,StandardCharsets.UTF_8));
        if(!result.isSuccessful() || result.getResult().isEmpty())return new Inspection(List.of(),Set.of(),Map.of());
        var unit=result.getResult().get();var resources=new ArrayList<Resource>();var types=new TreeSet<String>();
        var constants=new HashMap<String,String>();
        for(var field:unit.findAll(FieldDeclaration.class))if(field.isStatic() && field.isFinal())for(var v:field.getVariables())
            v.getInitializer().filter(Expression::isStringLiteralExpr).ifPresent(e->constants.put(v.getNameAsString(),e.asStringLiteralExpr().asString()));
        // Constructor defaults are literal arguments or constants declared in this compilation unit.
        for(var invocation:unit.findAll(ExplicitConstructorInvocationStmt.class))for(var arg:invocation.getArguments()) {
            String value=literal(arg,constants);if(configuration(value))resources.add(new Resource(value,role(value),line(arg)));
        }
        // Recognized default fields are evidence even when passed through a local frontend constructor.
        for(var field:unit.findAll(FieldDeclaration.class))if(field.isStatic() && field.isFinal())for(var v:field.getVariables()) {
            String value=constants.getOrDefault(v.getNameAsString(),"");
            if(Set.of("DEFAULT_ADD_ONS_FILE","DEFAULT_CONFIG_FILE").contains(v.getNameAsString()) && configuration(value))resources.add(new Resource(value,role(value),line(v)));
        }
        // Literal -addons/-config option plus an adjacent literal array assignment, as in COP Main.
        var assignments=unit.findAll(AssignExpr.class);
        for(int i=0;i+1<assignments.size();i++) {
            var a=assignments.get(i);var b=assignments.get(i+1);String option=literal(a.getValue(),constants),value=literal(b.getValue(),constants);
            if(Set.of("-addons","-config").contains(option) && a.getTarget().isArrayAccessExpr() && b.getTarget().isArrayAccessExpr()
                    && a.getTarget().asArrayAccessExpr().getName().equals(b.getTarget().asArrayAccessExpr().getName()) && configuration(value))
                resources.add(new Resource(value,option.equals("-addons")?"addons":"config",line(b)));
        }
        for(var t:unit.findAll(ClassOrInterfaceType.class)) {
            String name=qualify(t.getNameWithScope(),unit);if(name.startsWith("samples."))types.add(name);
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
        return new Inspection(List.copyOf(new LinkedHashSet<>(resources)),types,parents);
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
