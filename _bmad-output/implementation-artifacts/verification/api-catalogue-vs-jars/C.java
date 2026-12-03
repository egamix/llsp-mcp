import java.io.*;import java.lang.reflect.*;import java.net.*;import java.nio.file.*;import java.util.*;import java.util.stream.*;
public class C{
 static URLClassLoader L;
 static Class<?> load(String f){ String n=f; while(true){ try{return Class.forName(n,false,L);}catch(ClassNotFoundException|LinkageError e){ if(e instanceof LinkageError)err.merge(n+" "+e,1,Integer::sum); int i=n.lastIndexOf('.'); if(i<0)return null; n=n.substring(0,i)+"$"+n.substring(i+1); if(n.chars().filter(x->x=='$').count()>3)return null;} } }
 static Map<String,Integer> err=new TreeMap<>();
 static void all(Class<?> k,Set<Class<?>> o){ if(k==null||!o.add(k))return; all(k.getSuperclass(),o); for(var i:k.getInterfaces())all(i,o);}
 static String simp(Type t){ String s=t instanceof Class<?> c?c.getTypeName():t.getTypeName(); s=s.replaceAll("<.*>","").replace('$','.'); int i=s.lastIndexOf('.'); return i<0?s:s.substring(i+1);}
 static String key(String n,Class<?>[] p){return n+"("+Arrays.stream(p).map(C::simp).collect(Collectors.joining(","))+")";}
 static String gkey(String n,Type[] p){return n+"("+Arrays.stream(p).map(C::simp).collect(Collectors.joining(","))+")";}
 static String akey(String n,String a){ int i=a.indexOf('('); if(i<0)return n+"()"; String b=a.substring(i+1,a.lastIndexOf(')')).replaceAll("<.*?>","").replace("...","[]"); return n+"("+Arrays.stream(b.split(",")).map(String::trim).map(x->{int j=x.lastIndexOf('.');return j<0?x:x.substring(j+1);}).collect(Collectors.joining(","))+")";}
 public static void main(String[] a)throws Exception{
  URL[] u;try(var s=Stream.concat(Files.walk(Path.of(a[0])),Files.walk(Path.of("fxlib")))){u=s.filter(p->p.toString().endsWith(".jar")).map(p->{try{return p.toUri().toURL();}catch(Exception e){throw new RuntimeException(e);}}).toArray(URL[]::new);}
  L=new URLClassLoader(u,ClassLoader.getPlatformClassLoader());
  Map<String,Integer> r=new TreeMap<>(); List<String> bad=new ArrayList<>(); Map<String,Set<String>> doc=new HashMap<>(),docT=new HashMap<>();
  for(String l:Files.readAllLines(Path.of("cat.tsv"))){ String[] f=l.split("\t",-1); String k=f[0]; Class<?> c=load(f[1]); String v;
   docT.computeIfAbsent(f[1],x->new HashSet<>()); if(!k.equals("TYPE"))docT.get(f[1]).add(k.equals("METHOD")?"M"+f[2]:k.equals("CONSTRUCTOR")?"C":"F"+f[2]); 
   if(k.equals("METHOD")||k.equals("CONSTRUCTOR")) doc.computeIfAbsent(f[1],x->new HashSet<>()).add((k.charAt(0)=='M'?f[2]:"<init>")+"/"+(akey("",f[3]).equals("()")?0:akey("",f[3]).split(",").length));
   if(c==null)v="type missing"; else try{ if(k.equals("TYPE"))v="ok"; else{ Set<Class<?>> h=new LinkedHashSet<>(); all(c,h); if(c.isInterface())h.add(Object.class);
    if(k.equals("FIELD")||k.equals("ENUM_CONSTANT")){ v=h.stream().flatMap(x->Arrays.stream(x.getDeclaredFields())).anyMatch(x->x.getName().equals(f[2]))?"ok":"missing"; }
    else { boolean con=k.equals("CONSTRUCTOR"); String n=con?"<init>":f[2]; List<Executable> es=con?List.of(c.getDeclaredConstructors()):h.stream().flatMap(x->Arrays.stream(x.getDeclaredMethods())).filter(x->x.getName().equals(n)).map(x->(Executable)x).toList();
     String w=akey(n,f[3]); int cnt=w.endsWith("()")?0:w.split(",").length;
     if(es.stream().anyMatch(e->key(n,e.getParameterTypes()).equals(w)||gkey(n,e.getGenericParameterTypes()).equals(w)))v="ok";
     else if(es.stream().anyMatch(e->e.getParameterCount()==cnt))v="same name+count, types differ"; else v=es.isEmpty()?"missing":"no overload with that count"; } } }catch(LinkageError e){v="unloadable";}
   r.merge(k+" "+v,1,Integer::sum); if(!v.equals("ok"))bad.add(k+"\t"+v+"\t"+f[1]+"\t"+f[3]); }
  System.out.println(r); Files.write(Path.of("bad.tsv"),bad);
  // reverse: public/protected declared members of documented types
  Map<String,Integer> q=new TreeMap<>(); List<String> miss=new ArrayList<>();
  for(String t:docT.keySet()){ Class<?> c=load(t); if(c==null)continue; try{
   for(Method m:c.getDeclaredMethods()){ if(m.isSynthetic()||m.isBridge()||(m.getModifiers()&5)==0)continue; boolean ok=doc.getOrDefault(t,Set.of()).contains(m.getName()+"/"+m.getParameterCount()); q.merge("method "+(ok?"in catalog":"not"),1,Integer::sum); if(!ok)miss.add(t+"#"+key(m.getName(),m.getParameterTypes())); }
   for(Constructor<?> m:c.getDeclaredConstructors()){ if(m.isSynthetic()||(m.getModifiers()&5)==0)continue; boolean ok=doc.getOrDefault(t,Set.of()).contains("<init>/"+m.getParameterCount()); q.merge("ctor "+(ok?"in catalog":"not"),1,Integer::sum); if(!ok)miss.add(t+"#"+key("<init>",m.getParameterTypes())); }
   for(Field m:c.getDeclaredFields()){ if(m.isSynthetic()||(m.getModifiers()&5)==0)continue; boolean ok=docT.get(t).contains("F"+m.getName()); q.merge("field "+(ok?"in catalog":"not"),1,Integer::sum); if(!ok)miss.add(t+"#"+m.getName()); }
  }catch(LinkageError e){q.merge("unloadable type",1,Integer::sum);} }
  System.out.println(q); Files.write(Path.of("miss.tsv"),miss); Files.write(Path.of("err.txt"),err.keySet());
  int[] n={0,0}; Set<String> un=new TreeSet<>(); for(URL x:u)try(var z=new java.util.zip.ZipFile(new File(x.toURI()))){ z.stream().map(e->e.getName()).filter(e->e.startsWith("com/luciad/")&&e.endsWith(".class")).forEach(e->{ String fn=e.substring(0,e.length()-6).replace('/','.'); try{Class<?> c=Class.forName(fn,false,L); boolean p=true; for(Class<?> d=c;d!=null;d=d.getDeclaringClass())p&=(d.getModifiers()&Modifier.PUBLIC)!=0; if(p&&!c.isAnonymousClass()&&c.getCanonicalName()!=null&&!docT.containsKey(c.getCanonicalName()))un.add(c.getCanonicalName());}catch(Throwable t){} }); }
  System.out.println("public classes in jars, not in catalog: "+un.size()); Files.write(Path.of("undoc.txt"),un);
 }}
