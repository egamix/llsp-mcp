package com.luciadmcp.knowledge.domain;

import java.util.*;
import static com.luciadmcp.knowledge.domain.PreparationContext.*;

/** Candidate interpretations, never exact API proof, governance, or publication authority. */
public record AnalysisPackage(String version,String contextDigest,Provider provider,String recipeDigest,
        List<Claim> claims,List<Association> associations,List<String> issues,String digest) {
    public static final String VERSION="analysis-package/1";
    public enum Classification { CONCEPT_CANDIDATE, EXPLANATION_CANDIDATE }
    public enum AssociationType { EXPLAINS, APPLICATION_MEMBER, SHARED_IMPORT, USES_API_CANDIDATE }
    public record Provider(String name,String model,String configurationDigest) {
        public Provider { text(name);text(model);hash(configurationDigest);if(name.isBlank()||model.isBlank())throw invalid("INVALID_PROVIDER"); }
    }
    /** Longest Luciad name a mention may carry; resolution evidence and edge evidence stay bounded. */
    public static final int MAX_API_TOKEN=1024;
    /**
     * A Luciad type or member name a claim relies on, as written in the cited source. The model never selects a
     * catalog record: compilation (3.10) resolves the token through the deterministic catalog path, links exact
     * matches to the claim in both directions and keeps ambiguous/unresolved mentions explicit.
     */
    public record ApiMention(String token,List<Evidence> evidence) {
        public ApiMention { text(token);evidence=List.copyOf(evidence);
            if(token.isBlank()||token.length()>MAX_API_TOKEN)throw invalid("INVALID_API_MENTION");
            if(evidence.isEmpty())throw invalid("UNGROUNDED_API_MENTION"); }
    }
    public record Claim(String id,Classification classification,String concept,String explanation,List<Evidence> evidence,List<ApiMention> apiMentions) {
        public Claim { text(id);text(concept);text(explanation);Objects.requireNonNull(classification);evidence=List.copyOf(evidence);apiMentions=List.copyOf(apiMentions);
            if(id.isBlank()||concept.isBlank()||explanation.isBlank()||evidence.isEmpty())throw invalid("UNGROUNDED_CLAIM");
            if(apiMentions.size()>MAX_UNITS)throw invalid("UNIT_LIMIT"); }
    }
    public record Association(AssociationType type,String fromClaim,String targetSourceId,List<Evidence> evidence) {
        public Association { Objects.requireNonNull(type);text(fromClaim);text(targetSourceId);evidence=List.copyOf(evidence);
            if(evidence.isEmpty())throw invalid("UNGROUNDED_ASSOCIATION"); }
    }
    public record Approval(String version,String owner,String outputDigest,String contextDigest,String evidenceDigest) {
        public Approval { if(!"analysis-approval/1".equals(version))throw invalid("UNSUPPORTED_APPROVAL_VERSION");
            text(owner);if(owner.isBlank())throw invalid("INVALID_OWNER");hash(outputDigest);hash(contextDigest);hash(evidenceDigest); }
        /** Structural binding only. A copied/forged file grants no authority. */
        public void validateBinding(AnalysisPackage output) {
            if(!outputDigest.equals(output.digest()) || !contextDigest.equals(output.contextDigest())
                    || !evidenceDigest.equals(output.evidenceDigest()))throw invalid("STALE_APPROVAL");
        }
    }
    public AnalysisPackage {
        if(!VERSION.equals(version))throw invalid("UNSUPPORTED_ANALYSIS_VERSION");
        hash(contextDigest);Objects.requireNonNull(provider);hash(recipeDigest);hash(digest);
        claims=List.copyOf(claims);associations=List.copyOf(associations);issues=strings(issues);
        if(claims.size()>MAX_UNITS||associations.size()>MAX_UNITS)throw invalid("UNIT_LIMIT");
        var ids=new HashSet<String>();for(var c:claims)if(!ids.add(c.id()))throw invalid("DUPLICATE_CLAIM");
        for(var a:associations)if(!ids.contains(a.fromClaim()))throw invalid("FOREIGN_CLAIM");
        if(!digest.equals(outputDigest(contextDigest,provider,recipeDigest,claims,associations,issues)))throw invalid("OUTPUT_DIGEST_MISMATCH");
    }
    public static AnalysisPackage create(String context,Provider provider,String recipe,List<Claim> claims,List<Association> links,List<String> issues) {
        return new AnalysisPackage(VERSION,context,provider,recipe,claims,links,issues,outputDigest(context,provider,recipe,claims,links,issues));
    }
    public void validate(ContextStore store) {
        if(!contextDigest.equals(store.context().digest()))throw invalid("STALE_CONTEXT");
        for(var c:claims) {
            for(var e:c.evidence())store.content(e,MAX_READ_BYTES);
            for(var m:c.apiMentions())for(var e:m.evidence())store.content(e,MAX_READ_BYTES);
        }
        for(var a:associations) {
            if(store.context().units().stream().noneMatch(u->u.id().equals(a.targetSourceId())))throw invalid("FOREIGN_EVIDENCE");
            for(var e:a.evidence())store.content(e,MAX_READ_BYTES);
        }
    }
    public String evidenceDigest() {
        var f=new ArrayList<String>();
        for(var c:claims) { for(var e:c.evidence())evidenceFields(f,e);for(var m:c.apiMentions())for(var e:m.evidence())evidenceFields(f,e); }
        for(var a:associations)for(var e:a.evidence())evidenceFields(f,e);
        return ContentHashes.digest("analysis-evidence/1",f);
    }
    private static void evidenceFields(List<String> f,Evidence e) {
        f.addAll(List.of(e.sourceId(),e.sourceHash(),""+e.first(),""+e.last()));
        append(f,"hierarchy",e.descriptor().hierarchy());f.addAll(List.of(""+e.descriptor().page(),""+e.descriptor().slide(),e.descriptor().section(),""+e.descriptor().notes()));
    }
    private static String outputDigest(String context,Provider p,String recipe,List<Claim> claims,List<Association> links,List<String> issues) {
        var f=new ArrayList<>(List.of(context,p.name(),p.model(),p.configurationDigest(),recipe,""+claims.size()));
        for(var c:claims) {
            f.addAll(List.of(c.id(),c.classification().name(),c.concept(),c.explanation(),""+c.evidence().size()));for(var e:c.evidence())evidenceFields(f,e);
            f.add(""+c.apiMentions().size());
            for(var m:c.apiMentions()) { f.addAll(List.of(m.token(),""+m.evidence().size()));for(var e:m.evidence())evidenceFields(f,e); }
        }
        f.add(""+links.size());for(var a:links) { f.addAll(List.of(a.type().name(),a.fromClaim(),a.targetSourceId(),""+a.evidence().size()));for(var e:a.evidence())evidenceFields(f,e); }
        append(f,"issues",issues);return ContentHashes.digest(VERSION,f);
    }
}
