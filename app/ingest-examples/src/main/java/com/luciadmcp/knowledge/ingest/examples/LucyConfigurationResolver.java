package com.luciadmcp.knowledge.ingest.examples;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;
import static com.luciadmcp.knowledge.domain.PreparationContext.*;

/** Bounded, classpath-rooted interpretation of retained Lucy defaults. */
final class LucyConfigurationResolver {
    static final int MAX_DEPTH=64, MAX_WORK=100_000;
    record Reference(String name,String path,int line) {}
    record Result(Set<String> resources,List<Reference> classes,List<String> issues,int work) {}
    private record Addon(String type,String config,boolean excluded,String path,int line) {}
    private record Value(String text,String path,int line) {}
    private static final class Element {
        final String name;final int line;final List<Element> children=new ArrayList<>();final StringBuilder text=new StringBuilder();
        Element(String name,int line) {this.name=name;this.line=line;}
    }
    private final Map<String,byte[]> sources;
    private final Map<String,Set<String>> parents;
    private final Set<String> resources=new TreeSet<>();
    private final List<String> issues=new ArrayList<>();
    private int work;
    LucyConfigurationResolver(Map<String,byte[]> sources,Map<String,Set<String>> parents) {this.sources=sources;this.parents=parents;}
    static boolean admitted(String path) {
        return path.startsWith("resources/samples/") && (path.endsWith(".xml")||path.endsWith(".cfg")||path.endsWith(".properties"));
    }
    static void validate(Map<String,byte[]> sources) {
        // Security rejection applies even to an unreachable retained XML; never save a hostile bundle.
        for(var entry:sources.entrySet())if(entry.getKey().endsWith(".xml"))parseXml(entry.getValue(),entry.getKey(),new ArrayList<>());
    }
    Result resolve(Collection<SampleJavaConfigurationReferences.Resource> roots) {
        var classes=new ArrayList<Reference>();
        for(var root:roots) {
            String path=resource(root.name());
            if(root.role().equals("addons")) {
                var addons=xml(path,new LinkedHashSet<>());
                var removed=new HashSet<String>();var conflicting=new HashSet<String>();
                // Only source-proven inheritance replaces a configured superclass. Never inspect SDK JARs.
                for(var a:addons.values())if(!a.excluded())for(var b:addons.values())if(!a.type().equals(b.type()) && extendsType(a.type(),b.type(),new HashSet<>()))removed.add(b.type());
                for(var a:addons.values())if(!a.excluded())for(var b:addons.values())if(!b.excluded() && a.type().compareTo(b.type())<0
                        && !extendsType(a.type(),b.type(),new HashSet<>()) && !extendsType(b.type(),a.type(),new HashSet<>())) {
                    var common=new HashSet<>(parents.getOrDefault(a.type(),Set.of()));common.retainAll(parents.getOrDefault(b.type(),Set.of()));common.retainAll(addons.keySet());
                    if(!common.isEmpty()) {conflicting.add(a.type());conflicting.add(b.type());issue("CONFLICTING_SUBCLASS",a.path(),a.line());}
                }
                for(var a:addons.values())if(!a.excluded()&&!removed.contains(a.type())&&!conflicting.contains(a.type())) {
                    classes.add(new Reference(a.type(),a.path(),a.line()));
                    if(a.type().startsWith("samples.") && !knownAncestry(a.type(),addons.keySet(),new HashSet<>()))issue("UNKNOWN_CONFIGURATION_INHERITANCE",a.path(),a.line());
                    if(!a.config().isEmpty())classes.addAll(config(resource(a.config()),new LinkedHashSet<>()).values().stream()
                            .filter(v->localType(v.text())).map(v->new Reference(v.text(),v.path(),v.line())).toList());
                }
            } else classes.addAll(config(path,new LinkedHashSet<>()).values().stream().filter(v->localType(v.text()))
                    .map(v->new Reference(v.text(),v.path(),v.line())).toList());
        }
        return new Result(Set.copyOf(resources),List.copyOf(classes),List.copyOf(issues),work);
    }
    private boolean knownAncestry(String type,Set<String> configured,Set<String> seen) {
        tick();if(seen.size()>=MAX_DEPTH)throw invalid("CONFIGURATION_INHERITANCE_DEPTH_LIMIT");
        if(!seen.add(type))return false;if(!parents.containsKey(type))return false;
        for(String parent:parents.get(type))if(!configured.contains(parent)&&!knownAncestry(parent,configured,seen))return false;
        return true;
    }
    private boolean extendsType(String child,String parent,Set<String> seen) {
        tick();if(seen.size()>=MAX_DEPTH)throw invalid("CONFIGURATION_INHERITANCE_DEPTH_LIMIT");
        if(!seen.add(child))return false;
        for(String base:parents.getOrDefault(child,Set.of()))if(base.equals(parent)||extendsType(base,parent,seen))return true;
        return false;
    }
    private Map<String,Addon> xml(String path,LinkedHashSet<String> stack) {
        if(!enter(path,stack))return Map.of();
        try {
            var root=parseXml(sources.get(path),path,issues);if(root==null)return Map.of();
            if(!root.name.equals("addonConfiguration")) {issue("UNSUPPORTED_XML",path,root.line);return Map.of();}
            var nodes=new ArrayList<Element>();
            for(var child:root.children)if(child.name.equals("addons"))nodes.addAll(child.children);else if(child.name.equals("addon"))nodes.add(child);else issue("UNSUPPORTED_XML_BRANCH",path,child.line);
            var local=new TreeMap<String,Addon>();var duplicates=new HashSet<String>();var invalidTypes=new HashSet<String>();var inherited=new TreeMap<String,Addon>();var conflicts=new HashSet<String>();
            for(var node:nodes) {
                tick();
                if(node.name.equals("include")) {
                    if(!node.children.isEmpty()) {issue("UNSUPPORTED_XML_BRANCH",path,node.line);continue;}
                    for(var entry:xml(resource(node.text.toString().trim()),stack).entrySet()) {
                        if(inherited.putIfAbsent(entry.getKey(),entry.getValue())!=null)conflicts.add(entry.getKey());
                    }
                } else if(node.name.equals("addon")) {
                    var fields=new HashMap<String,Element>();boolean valid=true;
                    for(var field:node.children)if(!Set.of("class","configFile","exclude","name","priority").contains(field.name)||!field.children.isEmpty()||fields.putIfAbsent(field.name,field)!=null)valid=false;
                    var type=fields.get("class");String name=type==null?"":type.text.toString().trim();
                    if(!valid || !name.matches("[A-Za-z_$][\\w$]*(?:\\.[A-Za-z_$][\\w$]*)+")) {for(var field:node.children)if(field.name.equals("class"))invalidTypes.add(field.text.toString().trim());issue("UNSUPPORTED_XML_BRANCH",path,node.line);continue;}
                    var cfg=fields.get("configFile");var addon=new Addon(name,cfg==null?"":cfg.text.toString().trim(),fields.containsKey("exclude"),path,type.line);
                    if(local.putIfAbsent(name,addon)!=null)duplicates.add(name);
                } else issue("UNSUPPORTED_XML_BRANCH",path,node.line);
            }
            for(String conflict:conflicts)if(!local.containsKey(conflict)) {inherited.remove(conflict);issue("CONFLICTING_XML_INCLUDE",path,root.line);}
            inherited.putAll(local);
            for(String duplicate:duplicates) {inherited.remove(duplicate);issue("DUPLICATE_ADDON",path,root.line);}
            for(String invalidType:invalidTypes)inherited.remove(invalidType);
            return inherited;
        } finally {stack.remove(path);}
    }
    private Map<String,Value> config(String path,LinkedHashSet<String> stack) {
        if(!enter(path,stack))return Map.of();
        try {
            var local=new TreeMap<String,Value>();var duplicates=new HashSet<String>();
            String[] lines=new String(sources.get(path),StandardCharsets.ISO_8859_1).split("\\r?\\n",-1);
            for(int i=0;i<lines.length;i++) {
                tick();int first=i+1;String text=lines[i];
                while(continued(text)&&i+1<lines.length)text=text.substring(0,text.length()-1)+lines[++i].stripLeading();
                var props=new Properties();
                try {props.load(new StringReader(text));}catch(IllegalArgumentException|IOException e) {issue("MALFORMED_CFG",path,first);continue;}
                for(String key:props.stringPropertyNames()) {
                    // Exact class values in class/factory properties are declaration evidence; other strings are not.
                    String value=props.getProperty(key).trim();
                    if(local.putIfAbsent(key,new Value(value,path,first))!=null)duplicates.add(key);
                }
            }
            var merged=new TreeMap<String,Value>();var conflicts=new HashSet<String>();var include=duplicates.contains("includeConfig")?null:local.get("includeConfig");
            if(include!=null)for(String name:include.text().split(",",-1))for(var entry:config(resource(name.trim()),stack).entrySet())
                if(merged.putIfAbsent(entry.getKey(),entry.getValue())!=null)conflicts.add(entry.getKey());
            for(String conflict:conflicts)if(!local.containsKey(conflict)) {merged.remove(conflict);issue("CONFLICTING_CFG_INCLUDE",path,1);}
            merged.putAll(local);merged.remove("includeConfig");
            for(String key:duplicates) {merged.remove(key);issue("DUPLICATE_CFG_KEY",path,local.get(key).line());}
            merged.entrySet().removeIf(e->!classKey(e.getKey()));
            return merged;
        } finally {stack.remove(path);}
    }
    private static boolean classKey(String key) {String k=key.toLowerCase(Locale.ROOT);return k.contains("factory")||k.endsWith("class")||k.endsWith("classname");}
    private static boolean localType(String value) {return value.matches("samples(?:\\.[A-Za-z_$][\\w$]*)+");}
    private static boolean continued(String text) {int n=0;for(int i=text.length()-1;i>=0&&text.charAt(i)=='\\';i--)n++;return n%2==1;}
    private boolean enter(String path,LinkedHashSet<String> stack) {
        tick();if(stack.size()>=MAX_DEPTH)throw invalid("CONFIGURATION_DEPTH_LIMIT");
        if(stack.contains(path)) {issue("CONFIGURATION_CYCLE",path,1);return false;}
        if(!sources.containsKey(path)) {issue("MISSING_CONFIGURATION",path,1);return false;}
        resources.add(path);stack.add(path);return true;
    }
    private static String resource(String name) {
        if(name.isBlank())return "resources/__missing_configuration__";
        if(name.contains("${")||name.contains("{"))return "resources/__dynamic_configuration__";
        if(name.startsWith("/")||name.contains(":"))throw invalid("CONFIGURATION_RESOURCE_ESCAPE");
        path(name);return "resources/"+name;
    }
    private void tick() {if(++work>MAX_WORK)throw invalid("CONFIGURATION_WORK_LIMIT");}
    private void issue(String code,String path,int line) {issues.add(code+": "+path+":"+line);if(issues.size()>MAX_UNITS)throw invalid("UNIT_LIMIT");}
    private static Element parseXml(byte[] bytes,String path,List<String> issues) {
        if(bytes==null)return null;
        try {
            var factory=SAXParserFactory.newInstance();factory.setNamespaceAware(true);factory.setXIncludeAware(false);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING,true);factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities",false);factory.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
            var reader=factory.newSAXParser().getXMLReader();reader.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD,"");reader.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
            var roots=new ArrayList<Element>();var stack=new ArrayDeque<Element>();
            reader.setEntityResolver((publicId,systemId)->{throw invalid("UNSAFE_CONFIGURATION_XML");});
            var handler=new DefaultHandler() {
                Locator locator;int count;
                public void setDocumentLocator(Locator value) {locator=value;}
                public void startElement(String uri,String local,String qName,Attributes attrs) {
                    if(!uri.isEmpty()||!local.equals(qName))throw invalid("CONFIGURATION_NAMESPACE_COLLISION");
                    if(++count>MAX_WORK||stack.size()>=MAX_DEPTH)throw invalid("CONFIGURATION_XML_LIMIT");
                    var e=new Element(local,locator.getLineNumber());if(stack.isEmpty())roots.add(e);else stack.peek().children.add(e);stack.push(e);
                }
                public void characters(char[] ch,int start,int length) {if(!stack.isEmpty())stack.peek().text.append(ch,start,length);}
                public void endElement(String uri,String local,String qName) {stack.pop();}
                public void error(SAXParseException e) throws SAXException {throw e;}
                public void fatalError(SAXParseException e) throws SAXException {throw e;}
            };
            reader.setContentHandler(handler);reader.setErrorHandler(handler);reader.parse(new InputSource(new ByteArrayInputStream(bytes)));
            return roots.isEmpty()?null:roots.getFirst();
        } catch(IllegalArgumentException e) {throw e;}catch(Exception e) {
            // Xerces rejects declarations before content callbacks, including UTF-16 input.
            if(e instanceof SAXParseException && String.valueOf(e.getMessage()).contains("DOCTYPE"))throw invalid("UNSAFE_CONFIGURATION_XML");
            issues.add("MALFORMED_CONFIGURATION_XML: "+path);return null;
        }
    }
}
