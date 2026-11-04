package com.luciadmcp.knowledge.ingest.examples;

import com.github.javaparser.*;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.stmt.*;
import com.github.javaparser.ast.type.TypeParameter;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.luciadmcp.knowledge.domain.PreparationContext.*;

/** Syntax evidence only: never evaluates expressions, resolves a class loader or executes samples. */
final class ReflectiveSampleReferences {
    record Reference(String target,int line,String problem) {}
    record DeclaredType(String binaryName,String canonicalName) {}
    record Inspection(List<DeclaredType> types,List<Reference> references) {}
    private final JavaParser parser=new JavaParser(new ParserConfiguration()
            .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21));

    List<Reference> find(byte[] bytes,Set<String> classPackages) {
        return inspect(bytes,classPackages).references();
    }
    Inspection inspect(byte[] bytes,Set<String> classPackages) {
        var parsed=parser.parse(new String(bytes,StandardCharsets.UTF_8));
        if(!parsed.isSuccessful() || parsed.getResult().isEmpty())throw invalid("REFLECTION_PARSE_FAILED");
        var unit=parsed.getResult().get();var result=new ArrayList<Reference>();
        var types=new ArrayList<DeclaredType>();String pkg=unit.getPackageDeclaration().map(p->p.getNameAsString()+".").orElse("");
        for(var type:unit.getTypes())declaredTypes(type,pkg+type.getNameAsString(),pkg+type.getNameAsString(),types);
        boolean explicitJavaClass=unit.getImports().stream().anyMatch(i->!i.isStatic()&&!i.isAsterisk()&&i.getNameAsString().equals("java.lang.Class"));
        boolean importedShadow=!explicitJavaClass &&
                (classPackages.contains(unit.getPackageDeclaration().map(p->p.getNameAsString()).orElse(""))
                || unit.getImports().stream().anyMatch(i->i.isAsterisk()?classPackages.contains(i.getNameAsString()):
                    i.getNameAsString().endsWith(".Class")&&!i.getNameAsString().equals("java.lang.Class")));
        for(var call:unit.findAll(MethodCallExpr.class)) {
            if(!call.getNameAsString().equals("forName"))continue;
            String scope=call.getScope().map(Object::toString).orElse("");
            if(!(scope.equals("Class")&&!importedShadow&&!shadowed(call,"Class") || scope.equals("java.lang.Class")&&!shadowed(call,"java")))continue;
            int line=call.getBegin().map(p->p.line).orElse(1);
            if(call.getArguments().size()!=1 && call.getArguments().size()!=3)add(result,new Reference("",line,"UNSUPPORTED_OVERLOAD"));
            else if(!call.getArgument(0).isStringLiteralExpr())add(result,new Reference("",line,"NON_LITERAL_CLASS_NAME"));
            else {
                String name=call.getArgument(0).asStringLiteralExpr().asString();
                if(name.startsWith("[")) {
                    int offset=0;while(offset<name.length()&&name.charAt(offset)=='[')offset++;
                    if(offset<name.length()&&name.charAt(offset)=='L'&&name.endsWith(";"))name=name.substring(offset+1,name.length()-1);
                    else { if(name.contains("samples."))add(result,new Reference("",line,"INVALID_ARRAY_DESCRIPTOR"));continue; }
                }
                if(!name.startsWith("samples."))continue;
                if(name.length()>4096 || !validName(name))add(result,new Reference("",line,"INVALID_CLASS_NAME"));
                else add(result,new Reference(name,line,""));
            }
        }
        return new Inspection(List.copyOf(types),List.copyOf(result));
    }
    private static void add(List<Reference> refs,Reference ref) {
        refs.add(ref);if(refs.size()>MAX_UNITS)throw invalid("REFLECTION_REFERENCE_LIMIT");
    }
    private static boolean validName(String name) {
        for(String part:name.split("\\.",-1)) {
            if(part.isEmpty()||!Character.isJavaIdentifierStart(part.charAt(0)))return false;
            for(int i=1;i<part.length();i++)if(!Character.isJavaIdentifierPart(part.charAt(i)))return false;
        }
        return true;
    }
    private static void declaredTypes(TypeDeclaration<?> type,String binary,String canonical,List<DeclaredType> result) {
        result.add(new DeclaredType(binary,canonical));if(result.size()>MAX_UNITS)throw invalid("REFLECTION_TYPE_LIMIT");
        for(var member:type.getMembers())if(member instanceof TypeDeclaration<?> nested)
            declaredTypes(nested,binary+"$"+nested.getNameAsString(),canonical+"."+nested.getNameAsString(),result);
    }
    private static boolean shadowed(MethodCallExpr call,String name) {
        for(Node at=call;at!=null;at=at.getParentNode().orElse(null)) {
            if(at instanceof CompilationUnit u&&u.getTypes().stream().anyMatch(t->t.getNameAsString().equals(name)))return true;
            if(at instanceof VariableDeclarator v && v.getNameAsString().equals(name))return true;
            if(at instanceof CallableDeclaration<?> c && c.getParameters().stream().anyMatch(p->p.getNameAsString().equals(name)))return true;
            if(at instanceof LambdaExpr l && l.getParameters().stream().anyMatch(p->p.getNameAsString().equals(name)))return true;
            if(at instanceof CatchClause c && c.getParameter().getNameAsString().equals(name))return true;
            if(at instanceof TypeDeclaration<?> type) {
                if(type.getNameAsString().equals(name))return true;
                if(membersShadow(type.getMembers(),name))return true;
                if(type instanceof RecordDeclaration r&&r.getParameters().stream().anyMatch(p->p.getNameAsString().equals(name)))return true;
            }
            if(at instanceof ObjectCreationExpr o&&o.getAnonymousClassBody().isPresent()) {
                var members=o.getAnonymousClassBody().get();
                if(members.stream().anyMatch(m->within(m,call))&&membersShadow(members,name))return true;
            }
            if(at instanceof EnumConstantDeclaration e&&e.getClassBody().stream().anyMatch(m->within(m,call))&&membersShadow(e.getClassBody(),name))return true;
            if((at instanceof TypeDeclaration<?> || at instanceof CallableDeclaration<?>) && at.getChildNodes().stream()
                    .anyMatch(n->n instanceof TypeParameter t&&t.getNameAsString().equals(name)))return true;
            if(at instanceof ForEachStmt f && within(f.getBody(),call)&&f.getVariable().getVariables().stream().anyMatch(v->v.getNameAsString().equals(name)))return true;
            if(at instanceof TryStmt t&&(within(t.getTryBlock(),call)||t.getResources().stream().anyMatch(r->within(r,call))))
                for(var resource:t.getResources())if(resource instanceof VariableDeclarationExpr v&&v.getVariables().stream()
                        .anyMatch(d->d.getNameAsString().equals(name)&&before(d,call)))return true;
            if(at instanceof ForStmt f) {
                for(var init:f.getInitialization())if(init instanceof VariableDeclarationExpr v && v.getVariables().stream()
                        .anyMatch(d->d.getNameAsString().equals(name)&&before(d,call)))return true;
                if(f.getCompare().isPresent()&&!within(f.getCompare().get(),call)&&binding(f.getCompare().get(),true,name))return true;
            }
            if(at instanceof IfStmt i && (within(i.getThenStmt(),call)&&binding(i.getCondition(),true,name)
                    || i.getElseStmt().isPresent()&&within(i.getElseStmt().get(),call)&&binding(i.getCondition(),false,name)))return true;
            if(at instanceof WhileStmt w && within(w.getBody(),call)&&binding(w.getCondition(),true,name))return true;
            if(at instanceof ConditionalExpr c && (within(c.getThenExpr(),call)&&binding(c.getCondition(),true,name)
                    || within(c.getElseExpr(),call)&&binding(c.getCondition(),false,name)))return true;
            if(at instanceof BinaryExpr b && within(b.getRight(),call) &&
                    (b.getOperator()==BinaryExpr.Operator.AND&&binding(b.getLeft(),true,name)
                    || b.getOperator()==BinaryExpr.Operator.OR&&binding(b.getLeft(),false,name)))return true;
            if(at instanceof SwitchEntry e && e.getLabels().stream().anyMatch(l->pattern(l,name)))return true;
            if(at instanceof BlockStmt b)for(var statement:b.getStatements()) {
                if(!before(statement,call))continue;
                if(statement instanceof ExpressionStmt e && e.getExpression() instanceof VariableDeclarationExpr v
                        && v.getVariables().stream().anyMatch(d->d.getNameAsString().equals(name)&&before(d,call)))return true;
                if(statement instanceof LocalClassDeclarationStmt l&&l.getClassDeclaration().getNameAsString().equals(name))return true;
                if(statement instanceof IfStmt i && !within(i,call) &&
                        (abrupt(i.getThenStmt())&&binding(i.getCondition(),false,name)
                        || i.getElseStmt().isPresent()&&abrupt(i.getElseStmt().get())&&binding(i.getCondition(),true,name)))return true;
            }
        }
        return false;
    }
    private static boolean membersShadow(Iterable<? extends BodyDeclaration<?>> members,String name) {
        for(var member:members) {
            if(member instanceof FieldDeclaration f&&f.getVariables().stream().anyMatch(v->v.getNameAsString().equals(name)))return true;
            if(member instanceof TypeDeclaration<?> nested&&nested.getNameAsString().equals(name))return true;
        }
        return false;
    }
    private static boolean before(Node declaration,Node use) {
        if(declaration.getBegin().isEmpty()||use.getBegin().isEmpty())return false;
        var a=declaration.getBegin().get();var b=use.getBegin().get();return a.line<b.line || a.line==b.line&&a.column<=b.column;
    }
    private static boolean within(Node scope,Node use) { return scope==use||scope.isAncestorOf(use); }
    private static boolean pattern(Node node,String name) {
        return node.findAll(TypePatternExpr.class).stream().anyMatch(p->p.getNameAsString().equals(name));
    }
    private static boolean binding(Expression expression,boolean outcome,String name) {
        if(expression instanceof EnclosedExpr e)return binding(e.getInner(),outcome,name);
        if(expression instanceof UnaryExpr u&&u.getOperator()==UnaryExpr.Operator.LOGICAL_COMPLEMENT)return binding(u.getExpression(),!outcome,name);
        if(expression instanceof InstanceOfExpr i)return outcome&&i.getPattern().isPresent()&&pattern(i.getPattern().get(),name);
        if(expression instanceof BinaryExpr b) {
            if(b.getOperator()==BinaryExpr.Operator.AND)return outcome?
                    binding(b.getLeft(),true,name)||binding(b.getRight(),true,name):
                    binding(b.getLeft(),false,name)&&(binding(b.getLeft(),true,name)||binding(b.getRight(),false,name));
            if(b.getOperator()==BinaryExpr.Operator.OR)return !outcome?
                    binding(b.getLeft(),false,name)||binding(b.getRight(),false,name):
                    binding(b.getLeft(),true,name)&&(binding(b.getLeft(),false,name)||binding(b.getRight(),true,name));
        }
        return false;
    }
    private static boolean abrupt(Statement statement) {
        if(statement instanceof ReturnStmt||statement instanceof ThrowStmt||statement instanceof BreakStmt||statement instanceof ContinueStmt)return true;
        if(statement instanceof BlockStmt b&&!b.getStatements().isEmpty())return abrupt(b.getStatements().get(b.getStatements().size()-1));
        return statement instanceof IfStmt i&&i.getElseStmt().isPresent()&&abrupt(i.getThenStmt())&&abrupt(i.getElseStmt().get());
    }
}
