package com.luciadmcp.knowledge.cli;

import com.luciadmcp.knowledge.cli.embed.EmbedService;
import com.luciadmcp.knowledge.cli.pipeline.BuildContext;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Saves document vectors for one staged build: a preparation step between two {@code ingest} runs, so
 * {@code ingest} itself never calls a model (AD-9). Uses the in-app model, or a local Ollama when
 * {@code --ollama-model} is given.
 */
public final class EmbedCommand {
    private static final Set<String> REQUIRED = Set.of("--out", "--sdk-version", "--build", "--model");
    private static final Set<String> OPTIONAL = Set.of("--ollama-model", "--ollama-url", "--workers");

    public void run(String[] args, PrintStream out) {
        Map<String, String> options = new HashMap<>();
        for (int i = 0; i < args.length; i += 2) {
            if (!REQUIRED.contains(args[i]) && !OPTIONAL.contains(args[i]))
                throw new CliException(CliError.of(CliErrorCode.UNKNOWN_OPTION, "unknown option; embed accepts "
                        + "--out, --sdk-version, --build, --model, --ollama-model, --ollama-url, --workers", args[i]));
            if (i + 1 == args.length || args[i + 1].startsWith("--"))
                throw new CliException(CliError.of(CliErrorCode.MISSING_OPTION_VALUE, "option requires a value", args[i]));
            if (options.putIfAbsent(args[i], args[i + 1]) != null)
                throw new CliException(CliError.of(CliErrorCode.DUPLICATE_OPTION, "option supplied more than once", args[i]));
        }
        for (String name : REQUIRED) if (!options.containsKey(name))
            throw new CliException(CliError.of(CliErrorCode.MISSING_REQUIRED_OPTION, "required option is missing", name));
        String build = options.get("--build"), sdk = options.get("--sdk-version");
        if (!build.matches("b-[a-f0-9]{64}") || !BuildContext.isSafeSdkVersionSegment(sdk))
            throw new CliException(CliError.of(CliErrorCode.INVALID_OPTION_VALUE, "invalid --build or --sdk-version", build));
        if (options.containsKey("--ollama-url") && !options.containsKey("--ollama-model"))
            throw new CliException(CliError.of(CliErrorCode.MISSING_REQUIRED_OPTION, "--ollama-url requires", "--ollama-model"));
        Path output = Path.of(options.get("--out"));
        var context = new BuildContext(build, build.substring(2), output.resolve(".staging").resolve(build), sdk);
        try (var writer = BundleRepository.writer(output)) {
            var fingerprint = EmbedService.run(output, context.stagingDir(), context.catalogDbPath(), Path.of(options.get("--model")),
                    new EmbedService.Options(options.get("--ollama-model"), options.getOrDefault("--ollama-url", "http://127.0.0.1:11434"),
                            workers(options.get("--workers"))), out);
            out.println("EMBEDDED " + sdk + " " + build + " " + fingerprint.digest());
        }
    }

    private static int workers(String value) {
        if (value == null) return 0;
        if (!value.matches("[1-9][0-9]{0,2}"))
            throw new CliException(CliError.of(CliErrorCode.INVALID_OPTION_VALUE, "value for --workers must be 1-999", value));
        return Integer.parseInt(value);
    }
}
