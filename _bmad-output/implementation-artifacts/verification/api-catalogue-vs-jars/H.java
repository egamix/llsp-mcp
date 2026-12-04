import java.lang.reflect.*;import java.net.*;import java.nio.file.*;import java.util.*;import java.util.stream.*;
public class H{
 static URLClassLoader L;
 static Class<?> load(String n){ String t=n; while(true){ try{return Class.forName(t,false,L);}catch(ClassNotFoundException|LinkageError e){ int i=t.lastIndexOf('.'); if(i<0)return null; t=t.substring(0,i)+"$"+t.substring(i+1);} } }
 static String name(Class<?> c){return c.getName().replace('$','.');}
 static void sup(Class<?> k,Set<Class<?>> o){ if(k==null)return; for(Class<?> s:Stream.concat(Stream.ofNullable(k.getSuperclass()),Arrays.stream(k.getInterfaces())).toList()) if(o.add(s))sup(s,o);}
 public static void main(String[] a)throws Exception{
  URL[] u;try(var s=Files.walk(Path.of(a[0]))){u=s.filter(p->p.toString().endsWith(".jar")).map(p->{try{return p.toUri().toURL();}catch(Exception e){throw new RuntimeException(e);}}).toArray(URL[]::new);}
  L=new URLClassLoader(u,ClassLoader.getPlatformClassLoader());
  Set<String> types=new HashSet<>(Files.readAllLines(Path.of("types.tsv")));
  Map<String,Set<String>> g=new HashMap<>(); for(String l:Files.readAllLines(Path.of("edges.tsv"))){String[] f=l.split("\t");g.computeIfAbsent(f[0],x->new HashSet<>()).add(f[1]);}
  int loaded=0,missingTypes=0,missingEdges=0,hiddenSuper=0,jdkSuper=0; List<String> ex=new ArrayList<>(); Map<String,Integer> jdk=new TreeMap<>();
  for(String t:types){ Class<?> c=load(t); if(c==null)continue; loaded++;
   Set<Class<?>> all=new LinkedHashSet<>(); sup(c,all);
   Set<String> want=all.stream().map(H::name).filter(types::contains).collect(Collectors.toSet());
   Set<String> have=new HashSet<>(); Deque<String> q=new ArrayDeque<>(List.of(t)); while(!q.isEmpty()) for(String s:g.getOrDefault(q.pop(),Set.of())) if(have.add(s))q.add(s);
   want.removeAll(have); if(!want.isEmpty()){missingTypes++;missingEdges+=want.size(); if(ex.size()<12)ex.add(t+" -> missing "+want);}
   if(all.stream().anyMatch(s->s.getName().startsWith("com.luciad")&&!types.contains(name(s))))hiddenSuper++;
   for(Class<?> s=c.getSuperclass();s!=null&&s!=Object.class;s=s.getSuperclass()) if(!s.getName().startsWith("com.luciad")){jdkSuper++;jdk.merge(s.getName(),1,Integer::sum);break;}
  }
  System.out.println("loaded="+loaded+" typesMissingSupertypes="+missingTypes+" missingPairs="+missingEdges+" typesWithHiddenLuciadSupertype="+hiddenSuper+" typesExtendingJdkClass="+jdkSuper);
  ex.forEach(System.out::println);
  jdk.entrySet().stream().sorted((x,y)->y.getValue()-x.getValue()).limit(10).forEach(System.out::println);
 }}
