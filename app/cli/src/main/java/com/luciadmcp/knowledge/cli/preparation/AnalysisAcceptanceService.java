package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.domain.AnalysisPackage;
import com.luciadmcp.knowledge.domain.ContentHashes;
import com.luciadmcp.knowledge.domain.PreparationContext;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Offline admission of an operator-supplied agent draft. This operation grants no approval. */
public final class AnalysisAcceptanceService {
    public static final String CONFIGURATION_DOMAIN = "analysis-acceptance-configuration/1";
    public static final int MAX_RECIPE_BYTES = PreparationContext.MAX_READ_BYTES;

    public enum Code { INVALID_OPTIONS, INVALID_INPUT, OUT_OF_SELECTION, OUTPUT_INSIDE_CONTEXT,
        SOURCE_ESCAPE, CONFLICTING_OUTPUT, OUTPUT_BUSY, IO_FAILURE }

    /** Only bounded reason tokens reach the command line; local paths and parser payloads do not. */
    public static final class Failure extends IllegalArgumentException {
        private final Code code;
        public Failure(Code code, String reason) {
            super(code.name()+":"+(reason != null && reason.matches("[A-Z_]{1,64}") ? reason : "REJECTED"));
            this.code=code;
        }
        public Code code() { return code; }
    }

    public record Draft(String version, List<AnalysisPackage.Claim> claims,
            List<AnalysisPackage.Association> associations, List<String> issues) {
        public Draft {
            if(!"analysis-draft/1".equals(version))throw PreparationContext.invalid("UNSUPPORTED_DRAFT_VERSION");
            claims=List.copyOf(claims);associations=List.copyOf(associations);issues=PreparationContext.strings(issues);
            if(claims.isEmpty())throw PreparationContext.invalid("EMPTY_CLAIMS");
            if(claims.size()>PreparationContext.MAX_UNITS || associations.size()>PreparationContext.MAX_UNITS)
                throw PreparationContext.invalid("UNIT_LIMIT");
        }
    }

    public record Selection(List<String> sourceIds) {
        public Selection {
            sourceIds=PreparationContext.strings(sourceIds);
            if(sourceIds.isEmpty())throw PreparationContext.invalid("EMPTY_SELECTION");
            var unique=new HashSet<String>();
            for(String id:sourceIds) {
                if(!id.matches("s-[0-9a-f]{64}"))throw PreparationContext.invalid("INVALID_SOURCE_ID");
                if(!unique.add(id))throw PreparationContext.invalid("DUPLICATE_SOURCE_ID");
            }
        }
    }

    public Path accept(Path contextDirectory, Path draftFile, Path selectionFile, String providerName,
            String model, Path recipeFile, Path outputDirectory) {
        try {
            PreparationContext.text(providerName);PreparationContext.text(model);
            if(providerName.isBlank() || model.isBlank())throw PreparationContext.invalid("INVALID_PROVIDER");
            Path contextPath=unlinked(contextDirectory), out=unlinked(outputDirectory);
            if(out.startsWith(contextPath))throw new Failure(Code.OUTPUT_INSIDE_CONTEXT,"OUTPUT_INSIDE_CONTEXT");
            var store=ContextSnapshotStore.open(contextPath);
            var draft=ContextSnapshotStore.read(inputFile(draftFile),Draft.class,PreparationContext.MAX_BYTES);
            var selection=ContextSnapshotStore.read(inputFile(selectionFile),Selection.class,PreparationContext.MAX_BYTES);
            var selected=new HashSet<>(selection.sourceIds());
            var admitted=new HashSet<String>();store.context().units().forEach(u->admitted.add(u.id()));
            if(!admitted.containsAll(selected))throw PreparationContext.invalid("FOREIGN_SELECTION");
            for(var claim:draft.claims()) {
                scope(selected,claim.evidence());
                for(var mention:claim.apiMentions())scope(selected,mention.evidence());
            }
            for(var association:draft.associations()) {
                if(!selected.contains(association.targetSourceId()))throw new Failure(Code.OUT_OF_SELECTION,"ASSOCIATION_TARGET");
                scope(selected,association.evidence());
            }
            byte[] recipe;
            try(var in=Files.newInputStream(inputFile(recipeFile))) {
                recipe=in.readNBytes(MAX_RECIPE_BYTES+1);
                if(recipe.length>MAX_RECIPE_BYTES)throw PreparationContext.invalid("RECIPE_TOO_LARGE");
            }
            var fields=new ArrayList<String>(List.of(providerName,model,""+selected.size()));
            fields.addAll(selected.stream().sorted().toList());
            var provider=new AnalysisPackage.Provider(providerName,model,ContentHashes.digest(CONFIGURATION_DOMAIN,fields));
            var analysis=AnalysisPackage.create(store.context().digest(),provider,ContentHashes.sourceHash(recipe),
                    draft.claims(),draft.associations(),draft.issues());
            analysis.validate(store);
            if(ContextSnapshotStore.bytes(analysis).length>PreparationContext.MAX_BYTES)
                throw PreparationContext.invalid("SNAPSHOT_TOO_LARGE");
            // Serialize cooperating writers before the existing immutable atomic-write helper's replay check.
            Files.createDirectories(out);
            Path lock=out.resolve(".accept-analysis.lock"), target=out.resolve(analysis.digest()+".json");
            unlinked(target);
            try {
                Files.createFile(lock);
            } catch(FileAlreadyExistsException busy) { throw new Failure(Code.OUTPUT_BUSY,"OUTPUT_BUSY"); }
            try {
                if(Files.exists(target,LinkOption.NOFOLLOW_LINKS)) {
                    var existing=ContextSnapshotStore.readAnalysis(target,store);
                    if(!existing.equals(analysis))throw new Failure(Code.CONFLICTING_OUTPUT,"CONFLICTING_DIGEST_OVERWRITE");
                }
                Path result=ContextSnapshotStore.writeAnalysis(out,analysis,store);
                if(!ContextSnapshotStore.readAnalysis(result,store).equals(analysis))
                    throw new Failure(Code.CONFLICTING_OUTPUT,"INVALID_REPLAY");
                return result;
            } finally { Files.deleteIfExists(lock); }
        } catch(Failure failure) { throw failure; }
        catch(IOException e) { throw new Failure(Code.IO_FAILURE,"ACCEPTANCE_IO_FAILED"); }
        catch(java.io.UncheckedIOException e) { throw new Failure(Code.IO_FAILURE,"ACCEPTANCE_IO_FAILED"); }
        catch(IllegalArgumentException | NullPointerException e) { throw new Failure(Code.INVALID_INPUT,e.getMessage()); }
    }

    private static void scope(Set<String> selected,List<PreparationContext.Evidence> evidence) {
        for(var ref:evidence)if(!selected.contains(ref.sourceId()))throw new Failure(Code.OUT_OF_SELECTION,"EVIDENCE_SOURCE");
    }

    /** Reject link/junction aliases, including dangling output targets, before following any input. */
    private static Path unlinked(Path path) throws IOException {
        Path absolute=path.toAbsolutePath().normalize();
        if(absolute.toString().startsWith("\\\\") || absolute.toString().startsWith("//"))
            throw new Failure(Code.SOURCE_ESCAPE,"NON_LOCAL_PATH");
        for(Path part=absolute;part!=null;part=part.getParent()) {
            if(Files.isSymbolicLink(part) || Files.exists(part,LinkOption.NOFOLLOW_LINKS)
                    && !part.toRealPath().equals(part.toRealPath(LinkOption.NOFOLLOW_LINKS)))
                throw new Failure(Code.SOURCE_ESCAPE,"LINKED_PATH");
        }
        return ContextSnapshotStore.canonical(absolute);
    }

    private static Path inputFile(Path path) throws IOException {
        Path file=unlinked(path);
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))throw PreparationContext.invalid("INVALID_INPUT_FILE");
        return file;
    }
}
