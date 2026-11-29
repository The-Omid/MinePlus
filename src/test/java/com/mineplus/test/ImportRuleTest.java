package com.mineplus.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Enforces the layered import rules from ADR 0010 against {@code src/main/java}.
 *
 * <p>Layers: {@code api} imports only {@code api}; {@code content} imports
 * {@code api} and {@code content}; {@code runtime} imports {@code api},
 * {@code content} and {@code runtime}; {@code platform} may import everything and
 * is the only layer that may touch Bukkit; {@code MineplusPlugin} wires platform
 * only. The package tree is still the pre-layering one, so {@link #layerOf} maps
 * today's top-level packages onto the layer they are being moved into; that map
 * shrinks to nothing as C1–C12 land and the layer rule then applies verbatim.
 *
 * <p>Report-only until the burn-down is done: violations are printed and the
 * runner exits 0. Pass {@code --enforce} (or set
 * {@code -Dmineplus.importrules.enforce=true}) to make violations fail the build.
 */
public final class ImportRuleTest {

    private enum Layer { API, CONTENT, RUNTIME, PLATFORM, PLUGIN }

    /** Target-package prefixes first; the rest are transitional. */
    private static final Map<String, Layer> LAYERS = new LinkedHashMap<>();

    static {
        LAYERS.put("com.mineplus.api", Layer.API);
        LAYERS.put("com.mineplus.content", Layer.CONTENT);
        LAYERS.put("com.mineplus.runtime", Layer.RUNTIME);
        LAYERS.put("com.mineplus.platform", Layer.PLATFORM);
        // Transitional mapping of today's tree onto the target layers.
        LAYERS.put("com.mineplus.sdk", Layer.API);
        LAYERS.put("com.mineplus.pack", Layer.CONTENT);
        LAYERS.put("com.mineplus.infrastructure.virtual", Layer.CONTENT);
        LAYERS.put("com.mineplus.infrastructure", Layer.PLATFORM);
        LAYERS.put("com.mineplus.config", Layer.PLATFORM);
        LAYERS.put("com.mineplus.bstats", Layer.PLATFORM);
        LAYERS.put("com.mineplus.util", Layer.PLATFORM);
    }

    private static final Map<Layer, Set<Layer>> MAY_IMPORT = Map.of(
            Layer.API, Set.of(Layer.API),
            Layer.CONTENT, Set.of(Layer.API, Layer.CONTENT),
            Layer.RUNTIME, Set.of(Layer.API, Layer.CONTENT, Layer.RUNTIME),
            Layer.PLATFORM, Set.of(Layer.API, Layer.CONTENT, Layer.RUNTIME, Layer.PLATFORM),
            Layer.PLUGIN, Set.of(Layer.PLATFORM));

    private static final List<String> violations = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        boolean enforce = System.getProperty("mineplus.importrules.enforce", "false").equals("true")
                || List.of(args).contains("--enforce");
        Path root = Path.of(System.getProperty("user.dir"), "src", "main", "java");
        if (!Files.isDirectory(root)) {
            System.out.println("ImportRuleTest: " + root + " not found; run from the project root");
            System.exit(1);
        }

        List<Path> sources;
        try (Stream<Path> walk = Files.walk(root)) {
            sources = walk.filter(path -> path.toString().endsWith(".java")).sorted().toList();
        }
        for (Path source : sources) {
            inspect(root.relativize(source).toString().replace('\\', '/'), Files.readAllLines(source));
        }

        Files.createDirectories(Path.of("build", "reports"));
        Files.writeString(Path.of("build", "reports", "import-rules.txt"), report());
        System.out.println("ImportRuleTest: " + sources.size() + " sources scanned, "
                + violations.size() + " violation(s)"
                + (enforce ? "" : " (report-only: not failing the build)"));
        for (String violation : violations) {
            System.out.println("  - " + violation);
        }
        if (enforce && !violations.isEmpty()) {
            System.exit(1);
        }
    }

    private static void inspect(String file, List<String> lines) {
        String packageName = null;
        int importsStart = 0;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (packageName == null && line.startsWith("package ")) {
                packageName = line.substring(8, line.indexOf(';')).strip();
            }
            if (line.startsWith("import ")) {
                importsStart = i;
                break;
            }
        }
        if (packageName == null) {
            return;
        }
        Layer owner = layerOf(packageName);
        String where = file + " [" + owner.name().toLowerCase(Locale.ROOT) + "]";

        for (int i = importsStart; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (!line.startsWith("import ")) {
                break;
            }
            String imported = line.substring(7, line.indexOf(';')).strip();
            if (imported.startsWith("static ")) {
                imported = imported.substring(7).strip();
            }

            if (imported.startsWith("org.bukkit")) {
                if (owner != Layer.PLATFORM && owner != Layer.PLUGIN) {
                    violations.add(where + " imports Bukkit type " + imported);
                }
            }
            if (imported.startsWith("com.google.gson")) {
                Layer target = layerOf(imported);
                if (target != Layer.CONTENT && target != Layer.PLATFORM) {
                    violations.add(where + " imports Gson " + imported + " outside content/platform");
                }
            }
            if (imported.startsWith("com.mineplus.")) {
                Layer target = layerOf(imported);
                Set<Layer> allowed = MAY_IMPORT.get(owner);
                if (allowed != null && !allowed.contains(target)) {
                    violations.add(where + " imports " + imported + " (" + target.name().toLowerCase(Locale.ROOT)
                            + "), which " + owner.name().toLowerCase(Locale.ROOT) + " may not import");
                }
            }
        }

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.contains("java.util.Random")) {
                violations.add(where + ": uses java.util.Random; take a seeded provider");
            }
            if (line.contains("Bukkit.getScheduler()") && !file.endsWith("util/SchedulerCompat.java")
                    && !file.startsWith("com/mineplus/bstats/")) {
                violations.add(where + ": calls Bukkit.getScheduler(); go through the scheduler seam");
            }
        }
    }

    private static Layer layerOf(String qualifiedName) {
        Layer best = null;
        int bestLength = -1;
        for (Map.Entry<String, Layer> entry : LAYERS.entrySet()) {
            String prefix = entry.getKey();
            if (qualifiedName.equals(prefix) || qualifiedName.startsWith(prefix + ".")
                    || qualifiedName.startsWith(prefix + "/")) {
                if (prefix.length() > bestLength) {
                    best = entry.getValue();
                    bestLength = prefix.length();
                }
            }
        }
        return best == null ? Layer.PLATFORM : best;
    }

    private static String report() {
        StringBuilder out = new StringBuilder("Import rules (report-only)\n");
        for (String violation : violations) {
            out.append("- ").append(violation).append('\n');
        }
        return out.toString();
    }
}
