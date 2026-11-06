package com.luciadmcp.knowledge.ingest.examples;

import com.github.javaparser.*;
import com.github.javaparser.ast.*;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.stmt.*;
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
            String value=literal(arg);if(configuration(value))resources.add(new Resource(value,role(value),line(arg)));
            else if(arg.isNameExpr() && (constants.containsKey(arg.asNameExpr().getNameAsString())||duplicateConstants.contains(arg.asNameExpr().getNameAsString())))problems.add(new Problem(line(arg),"NON_LITERAL_CONFIGURATION_DEFAULT"));
        }
        // Recognized default fields are evidence even when passed through a local frontend constructor.
        for(var field:unit.findAll(FieldDeclaration.class))if(field.isStatic() && field.isFinal() && frontendOwner(field,unit,frontends))for(var v:field.getVariables()) {
            String value=v.getInitializer().filter(Expression::isStringLiteralExpr).map(i->i.asStringLiteralExpr().asString()).orElse("");
            if(Set.of("DEFAULT_ADD_ONS_FILE","DEFAULT_CONFIG_FILE").contains(v.getNameAsString())) {
                boolean uncertainUse=unit.findAll(NameExpr.class).stream().anyMatch(use->use.getNameAsString().equals(v.getNameAsString()) && literal(use).isEmpty()
                        && (use.getParentNode().orElse(null) instanceof ExplicitConstructorInvocationStmt c && frontendOwner(c,unit,frontends)
                            || use.getParentNode().orElse(null) instanceof MethodCallExpr call && lucyLauncher(call,unit)));
                if(configuration(value)&&!uncertainUse)resources.add(new Resource(value,role(value),line(v)));
                else problems.add(new Problem(line(v),"NON_LITERAL_CONFIGURATION_DEFAULT"));
            }
        }
        // Literal launch options on the known Lucy launcher, not arbitrary method/string occurrences.
        for(var call:unit.findAll(MethodCallExpr.class))if(lucyLauncher(call,unit)) {
            for(int i=0;i+1<call.getArguments().size();i++) {
                String option=literal(call.getArgument(i)), value=literal(call.getArgument(i+1));
                if(Set.of("-addons","-config").contains(option)) {
                    if(configuration(value))resources.add(new Resource(value,option.equals("-addons")?"addons":"config",line(call.getArgument(i+1))));
                    else problems.add(new Problem(line(call.getArgument(i+1)),"NON_LITERAL_CONFIGURATION_RESOURCE"));
                }
            }
        }
        // Only the immediately consumed, straight-line COP shape establishes array defaults.
        for(var call:unit.findAll(MethodCallExpr.class))if(lucyLauncher(call,unit) && call.getArguments().size()==1
                && call.getArgument(0).isNameExpr() && call.getParentNode().orElse(null) instanceof ExpressionStmt statement
                && statement.getParentNode().orElse(null) instanceof BlockStmt block) {
            int at=block.getStatements().indexOf(statement);
            if(at<2)continue;
            var a=assignment(block.getStatement(at-2));var b=assignment(block.getStatement(at-1));
            if(a==null || b==null || !a.getTarget().isArrayAccessExpr() || !b.getTarget().isArrayAccessExpr())continue;
            var left=a.getTarget().asArrayAccessExpr();var right=b.getTarget().asArrayAccessExpr();
            String option=literal(a.getValue()),value=literal(b.getValue());
            if(!Set.of("-addons","-config").contains(option) || !left.getName().equals(call.getArgument(0)) || !right.getName().equals(call.getArgument(0)))continue;
            if(consecutive(left.getIndex(),right.getIndex(),call.getArgument(0)) && configuration(value))
                resources.add(new Resource(value,option.equals("-addons")?"addons":"config",line(b)));
            else problems.add(new Problem(line(b),"UNSUPPORTED_CONFIGURATION_ARRAY"));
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
    private static String literal(Expression e) {
        if(e.isStringLiteralExpr())return e.asStringLiteralExpr().asString();
        if(!e.isNameExpr())return "";
        String name=e.asNameExpr().getNameAsString();
        // A syntax-only constant lookup cannot cross a local/parameter binding or another type.
        TypeDeclaration<?> owner=e.findAncestor(TypeDeclaration.class).orElse(null);if(owner==null)return "";
        var fields=owner.getFields().stream().flatMap(f->f.getVariables().stream()).filter(v->v.getNameAsString().equals(name)).toList();
        if(fields.size()!=1)return "";
        var variable=fields.getFirst();var declaration=(FieldDeclaration)variable.getParentNode().orElseThrow();
        if(!declaration.isStatic()||!declaration.isFinal())return "";
        var callable=e.findAncestor(CallableDeclaration.class);
        if(callable.isEmpty() || callable.get().getParentNode().orElse(null)!=owner)return "";
        if((callable.get().findAll(Parameter.class).stream().anyMatch(p->p.getNameAsString().equals(name))
                || callable.get().findAll(VariableDeclarator.class).stream().filter(v->!(v.getParentNode().orElse(null) instanceof FieldDeclaration))
                        .anyMatch(v->v.getNameAsString().equals(name))))return "";
        return variable.getInitializer().filter(Expression::isStringLiteralExpr).map(i->i.asStringLiteralExpr().asString()).orElse("");
    }
    private static AssignExpr assignment(Statement statement) {
        if(!statement.isExpressionStmt() || !statement.asExpressionStmt().getExpression().isAssignExpr())return null;
        var value=statement.asExpressionStmt().getExpression().asAssignExpr();return value.getOperator()==AssignExpr.Operator.ASSIGN?value:null;
    }
    private static boolean consecutive(Expression first,Expression second,Expression array) {
        if(first.isIntegerLiteralExpr() && second.isIntegerLiteralExpr()) {
            try {long a=first.asIntegerLiteralExpr().asNumber().longValue(),b=second.asIntegerLiteralExpr().asNumber().longValue();return a>=0&&b==a+1;}
            catch(NumberFormatException e) {return false;}
        }
        // COP appends its defaults in the final two slots of the exact launcher array.
        if(first.isBinaryExpr() && second.isBinaryExpr()) {
            var a=first.asBinaryExpr();var b=second.asBinaryExpr();
            return a.getOperator()==BinaryExpr.Operator.MINUS && b.getOperator()==BinaryExpr.Operator.MINUS
                    && a.getLeft().isFieldAccessExpr() && b.getLeft().equals(a.getLeft())
                    && a.getLeft().asFieldAccessExpr().getNameAsString().equals("length") && a.getLeft().asFieldAccessExpr().getScope().equals(array)
                    && a.getRight().isIntegerLiteralExpr() && a.getRight().asIntegerLiteralExpr().getValue().equals("2")
                    && b.getRight().isIntegerLiteralExpr() && b.getRight().asIntegerLiteralExpr().getValue().equals("1");
        }
        return false;
    }
    private static boolean configuration(String name) {return name.endsWith(".xml")||name.endsWith(".cfg")||name.endsWith(".properties");}
    private static String role(String name) {return name.endsWith(".xml")?"addons":"config";}
    private static int line(Node node) {return node.getBegin().map(p->p.line).orElse(1);}
}
