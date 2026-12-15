package com.luciadmcp.knowledge.mcp;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * read-tools/5: the plain text of a raw HTML source excerpt (Work Item 5.9, part B). Block tags become line breaks, table
 * cells are joined with {@code " | "}, text inside {@code pre} keeps its spaces and line breaks, {@code script} and
 * {@code style} are dropped with their content, other tags are removed and their text kept, valid entities are decoded
 * and invalid or unknown ones stay as written. Every word of the visible text stays, in order.
 */
public final class HtmlText {
    private HtmlText() {}

    /** A real tag: {@code a<b} and {@code List<String>} are not. */
    static final Pattern TAG = Pattern.compile("</?([A-Za-z][A-Za-z0-9]*)(\\s[^>]*)?/?>");
    private static final Pattern ENTITY = Pattern.compile("&(?:#([0-9]{1,7})|#[xX]([0-9a-fA-F]{1,6})|([A-Za-z][A-Za-z0-9]{1,31}));");
    private static final java.util.Set<String> LINE = java.util.Set.of("p", "div", "li", "ul", "ol", "dl", "dt", "dd", "h1", "h2", "h3", "h4", "h5", "h6",
            "tr", "table", "blockquote", "br");
    private static final Map<String, Integer> NAMED = new HashMap<>();
    static {
        String table = ""
            + "AElig=198;Aacute=193;Acirc=194;Agrave=192;Alpha=913;Aring=197;Atilde=195;Auml=196;Beta=914;Ccedil=199;Chi=935;"
            + "Dagger=8225;Delta=916;ETH=208;Eacute=201;Ecirc=202;Egrave=200;Epsilon=917;Eta=919;Euml=203;Gamma=915;Iacute=20"
            + "5;Icirc=206;Igrave=204;Iota=921;Iuml=207;Kappa=922;Lambda=923;Mu=924;Ntilde=209;Nu=925;OElig=338;Oacute=211;Oc"
            + "irc=212;Ograve=210;Omega=937;Omicron=927;Oslash=216;Otilde=213;Ouml=214;Phi=934;Pi=928;Prime=8243;Psi=936;Rho="
            + "929;Scaron=352;Sigma=931;THORN=222;Tau=932;Theta=920;Uacute=218;Ucirc=219;Ugrave=217;Upsilon=933;Uuml=220;Xi=9"
            + "26;Yacute=221;Yuml=376;Zeta=918;aacute=225;acirc=226;acute=180;aelig=230;agrave=224;alefsym=8501;alpha=945;amp"
            + "=38;and=8743;ang=8736;aring=229;asymp=8776;atilde=227;auml=228;bdquo=8222;beta=946;brvbar=166;bull=8226;cap=87"
            + "45;ccedil=231;cedil=184;cent=162;chi=967;circ=710;clubs=9827;cong=8773;copy=169;crarr=8629;cup=8746;curren=164"
            + ";dArr=8659;dagger=8224;darr=8595;deg=176;delta=948;diams=9830;divide=247;eacute=233;ecirc=234;egrave=232;empty"
            + "=8709;emsp=8195;ensp=8194;epsilon=949;equiv=8801;eta=951;eth=240;euml=235;euro=8364;exist=8707;fnof=402;forall"
            + "=8704;frac12=189;frac14=188;frac34=190;frasl=8260;gamma=947;ge=8805;gt=62;hArr=8660;harr=8596;hearts=9829;hell"
            + "ip=8230;iacute=237;icirc=238;iexcl=161;igrave=236;image=8465;infin=8734;int=8747;iota=953;iquest=191;isin=8712"
            + ";iuml=239;kappa=954;lArr=8656;lambda=955;lang=9001;laquo=171;larr=8592;lceil=8968;ldquo=8220;le=8804;lfloor=89"
            + "70;lowast=8727;loz=9674;lrm=8206;lsaquo=8249;lsquo=8216;lt=60;macr=175;mdash=8212;micro=181;middot=183;minus=8"
            + "722;mu=956;nabla=8711;nbsp=160;ndash=8211;ne=8800;ni=8715;not=172;notin=8713;nsub=8836;ntilde=241;nu=957;oacut"
            + "e=243;ocirc=244;oelig=339;ograve=242;oline=8254;omega=969;omicron=959;oplus=8853;or=8744;ordf=170;ordm=186;osl"
            + "ash=248;otilde=245;otimes=8855;ouml=246;para=182;part=8706;permil=8240;perp=8869;phi=966;pi=960;piv=982;plusmn"
            + "=177;pound=163;prime=8242;prod=8719;prop=8733;psi=968;quot=34;rArr=8658;radic=8730;rang=9002;raquo=187;rarr=85"
            + "94;rceil=8969;rdquo=8221;real=8476;reg=174;rfloor=8971;rho=961;rlm=8207;rsaquo=8250;rsquo=8217;sbquo=8218;scar"
            + "on=353;sdot=8901;sect=167;shy=173;sigma=963;sigmaf=962;sim=8764;spades=9824;sub=8834;sube=8838;sum=8721;sup=88"
            + "35;sup1=185;sup2=178;sup3=179;supe=8839;szlig=223;tau=964;there4=8756;theta=952;thetasym=977;thinsp=8201;thorn"
            + "=254;tilde=732;times=215;trade=8482;uArr=8657;uacute=250;uarr=8593;ucirc=251;ugrave=249;uml=168;upsih=978;upsi"
            + "lon=965;uuml=252;weierp=8472;xi=958;yacute=253;yen=165;yuml=255;zeta=950;zwj=8205;zwnj=8204";
        for (String pair : table.split(";")) {
            int eq = pair.indexOf('=');
            NAMED.put(pair.substring(0, eq), Integer.parseInt(pair.substring(eq + 1)));
        }
        NAMED.put("apos", 39);
    }

    /** HTML element names; a match of {@link #TAG} with any other name (a generic such as {@code <TLcdMapScale>}) is text. */
    private static final java.util.Set<String> ELEMENTS = java.util.Set.of("a", "abbr", "acronym", "address", "area", "article", "aside", "b", "big",
            "blockquote", "body", "br", "button", "caption", "center", "cite", "code", "col", "colgroup", "dd", "del", "dfn", "div", "dl", "dt", "em",
            "figcaption", "figure", "font", "footer", "form", "h1", "h2", "h3", "h4", "h5", "h6", "head", "header", "hr", "html", "i", "iframe", "img",
            "input", "ins", "kbd", "label", "li", "link", "main", "map", "meta", "nav", "nobr", "object", "ol", "option", "p", "param", "pre", "q", "s",
            "samp", "script", "section", "select", "small", "span", "strike", "strong", "style", "sub", "sup", "table", "tbody", "td", "textarea",
            "tfoot", "th", "thead", "title", "tr", "tt", "u", "ul", "var", "wbr");

    private static boolean element(Matcher m) { return ELEMENTS.contains(m.group(1).toLowerCase(Locale.ROOT)); }

    public static boolean hasTag(String text) {
        Matcher m = TAG.matcher(text);
        while (m.find()) if (element(m)) return true;
        return false;
    }

    public static String plain(String html) {
        var out = new StringBuilder();
        var text = new StringBuilder();
        Matcher m = TAG.matcher(html);
        int at = 0, pre = 0, skip = 0, cells = 0;
        String skipping = null;
        while (m.find()) {
            if (!element(m)) continue;
            String name = m.group(1).toLowerCase(Locale.ROOT);
            boolean close = html.charAt(m.start() + 1) == '/', selfClosing = html.charAt(m.end() - 2) == '/';
            if (skip == 0) text.append(html, at, m.start());
            at = m.end();
            if (skip > 0) {
                if (name.equals(skipping)) { if (close) skip--; else if (!selfClosing) skip++; }
                continue;
            }
            flushText(out, text, pre > 0);
            if (name.equals("script") || name.equals("style")) { if (!close && !selfClosing) { skip = 1; skipping = name; } continue; }
            if (name.equals("pre")) { pre = Math.max(0, pre + (close ? -1 : 1)); out.append('\n'); continue; }
            if (name.equals("td") || name.equals("th")) { if (!close) { if (cells++ > 0) out.append(" | "); } continue; }
            if (LINE.contains(name)) { out.append('\n'); if (name.equals("tr")) cells = 0; }
        }
        if (skip == 0) text.append(html.substring(at));
        flushText(out, text, pre > 0);
        var lines = new java.util.ArrayList<String>();
        // Text outside pre is collapsed per line and empty lines are dropped; marked lines (inside pre) are kept as they are.
        for (String line : out.toString().split("\n", -1)) {
            if (line.startsWith(KEEP)) { lines.add(line.substring(KEEP.length())); continue; }
            String s = line.replaceAll("[ \\t\\x0B\\f\\r]+", " ").strip();
            if (!s.isEmpty()) lines.add(s);
        }
        while (!lines.isEmpty() && lines.getLast().isBlank()) lines.removeLast();
        while (!lines.isEmpty() && lines.getFirst().isBlank()) lines.removeFirst();
        return String.join("\n", lines);
    }

    /** Marks a line as inside pre. */
    private static final String KEEP = "\uE002";

    private static void flushText(StringBuilder out, StringBuilder text, boolean pre) {
        if (text.isEmpty()) return;
        String decoded = decode(text.toString());
        text.setLength(0);
        if (!pre) { out.append(decoded.replaceAll("\\s*\\n\\s*", " ")); return; }
        // Every line of pre text carries the mark; the first piece continues the line the tag started.
        String[] lines = decoded.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) out.append('\n');
            if (i > 0 || out.isEmpty() || out.charAt(out.length() - 1) == '\n') out.append(KEEP);
            out.append(lines[i]);
        }
    }

    static String decode(String text) {
        Matcher m = ENTITY.matcher(text);
        var out = new StringBuilder();
        int at = 0;
        while (m.find()) {
            Integer cp = null;
            if (m.group(1) != null) cp = Integer.parseInt(m.group(1));
            else if (m.group(2) != null) cp = Integer.parseInt(m.group(2), 16);
            else cp = NAMED.get(m.group(3));
            out.append(text, at, m.start());
            if (cp != null && cp > 0 && cp <= 0x10FFFF && !(cp >= 0xD800 && cp <= 0xDFFF)) out.appendCodePoint(cp);
            else out.append(m.group());
            at = m.end();
        }
        return out.append(text.substring(at)).toString();
    }
}
