package com.luciadmcp.knowledge.mcp;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

/**
 * One line per tool call and per refused HTTP request, written to standard error (standard output carries the stdio
 * transport). Lines hold the tool, outcome, time and size, never the request arguments.
 */
final class RequestLogLines {
    private static final int MAX_FIELD=120;

    private RequestLogLines() {}

    /** {@code outcome} is {@code OK} or the error code of the result. */
    static String tool(String transport,String name,Map<String,Object> result,long startNanos,int responseBytes) {
        String outcome="OK";
        if(result.get("error") instanceof Map<?,?> error && error.get("code")!=null)outcome=String.valueOf(error.get("code"));
        return now()+" mcp transport="+transport+" tool="+name+" outcome="+outcome+" ms="+millisSince(startNanos)+" bytes="+responseBytes;
    }

    static String refused(int status,String method,String path,String host,long millis) {
        return now()+" http status="+status+" method="+clean(method)+" path="+clean(path)+" host="+clean(host)+" ms="+millis;
    }

    /** Request text is untrusted: keep printable ASCII without spaces, so one request is one line with fixed fields. */
    static String clean(String value) {
        if(value==null || value.isEmpty())return "-";
        var out=new StringBuilder(Math.min(value.length(),MAX_FIELD));
        for(int i=0;i<value.length() && out.length()<MAX_FIELD;i++) {
            char c=value.charAt(i);
            out.append(c>0x20 && c<0x7f?c:'?');
        }
        if(value.length()>MAX_FIELD)out.append("...");
        return out.toString();
    }

    private static long millisSince(long startNanos) { return (System.nanoTime()-startNanos)/1_000_000; }

    private static String now() { return Instant.now().truncatedTo(ChronoUnit.MILLIS).toString(); }
}
