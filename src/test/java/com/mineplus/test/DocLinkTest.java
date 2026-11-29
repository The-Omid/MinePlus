package com.mineplus.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Checks that the documentation is navigable and honest about the plugin's
 * surface: every relative Markdown link in README.md and docs/ must resolve to a
 * file in the tree, and every {@code /mineplus <sub>} named in a doc must be a
 * subcommand the plugin registers.
 *
 * <p>The registered names are read from {@code MineplusPlugin} (the only place
 * that registers subcommands) and each subcommand's {@code name()} literal, so
 * renaming a subcommand without updating the docs fails {@code check}.
 */
public final class DocLinkTest {

    private static final Pattern LINK = Pattern.compile("\\]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)");
    private static final Pattern COMMAND = Pattern.compile("/mineplus\\s+([a-z][a-z0-9-]*)");
    private static final Pattern REGISTERED = Pattern.compile("commandRouter\\.register\\(new (?:[\\w.]+\\.)?(\\w+)\\(");
    private static final Pattern NAME = Pattern.compile("String name\\(\\)\\s*\\{\\s*return\\s+\"(\\w+)\";");

    public static void main(String[] args) throws Exception {
        Path root = Path.of(System.getProperty("user.dir"));
        List<Path> docs = new ArrayList<>();
        docs.add(root.resolve("README.md"));
        try (Stream<Path> walk = Files.walk(root.resolve("docs"))) {
            walk.filter(path -> path.toString().endsWith(".md")).sorted().forEach(docs::add);
        }

        Set<String> subcommands = registeredSubcommands(root);
        List<String> problems = new ArrayList<>();
        int links = 0;
        int commands = 0;

        for (Path doc : docs) {
            if (!Files.isRegularFile(doc)) {
                problems.add("missing documentation file " + relative(root, doc));
                continue;
            }
            String text = Files.readString(doc);
            String where = relative(root, doc);

            Matcher link = LINK.matcher(text);
            while (link.find()) {
                String target = link.group(1);
                if (isExternal(target)) {
                    continue;
                }
                String path = target.contains("#") ? target.substring(0, target.indexOf('#')) : target;
                if (path.isEmpty()) {
                    continue;
                }
                links++;
                Path resolved = doc.getParent().resolve(path).normalize();
                if (!Files.exists(resolved)) {
                    problems.add(where + ": link target does not exist: " + target);
                }
            }

            Matcher command = COMMAND.matcher(text);
            while (command.find()) {
                commands++;
                String sub = command.group(1);
                if (!subcommands.contains(sub) && !isProposal(where)) {
                    problems.add(where + ": /mineplus " + sub + " is not a registered subcommand");
                }
            }
        }

        System.out.println("DocLinkTest: " + docs.size() + " document(s), " + links
                + " relative link(s), " + commands + " /mineplus reference(s), "
                + problems.size() + " problem(s)");
        for (String problem : problems) {
            System.out.println("  - " + problem);
        }
        if (!problems.isEmpty()) {
            System.exit(1);
        }
    }

    /**
     * Proposals and ADRs may name commands that do not exist yet; links are still
     * checked there, command names are not.
     */
    private static boolean isProposal(String where) {
        return where.startsWith("docs/design/") || where.startsWith("docs/mega-plan/")
                || where.startsWith("docs/adr/");
    }

    private static boolean isExternal(String target) {
        return target.startsWith("http://") || target.startsWith("https://")
                || target.startsWith("mailto:") || target.startsWith("#");
    }

    private static Set<String> registeredSubcommands(Path root) throws IOException {
        Path plugin = root.resolve("src/main/java/com/mineplus/MineplusPlugin.java");
        Path commandDir = root.resolve("src/main/java/com/mineplus/infrastructure/command/sub");
        Set<String> names = new LinkedHashSet<>();
        Matcher registered = REGISTERED.matcher(Files.readString(plugin));
        while (registered.find()) {
            Path source = commandDir.resolve(registered.group(1) + ".java");
            if (!Files.isRegularFile(source)) {
                continue;
            }
            Matcher name = NAME.matcher(Files.readString(source));
            if (name.find()) {
                names.add(name.group(1));
            }
        }
        return names;
    }

    private static String relative(Path root, Path file) {
        return root.relativize(file).toString().replace('\\', '/');
    }

    private DocLinkTest() {
    }
}
