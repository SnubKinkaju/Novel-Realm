package com.novelrealm;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModule.AllowedDependency;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.core.NamedInterface;

/**
 * The module graph of {@code docs/architecture/api.md}, between its {@code module-graph} markers, is the one the
 * modules of the API declare in {@code allowedDependencies}: a mermaid flowchart of the business modules and the
 * platform libraries, each arrow labelled with the named interfaces it reaches. {@code mise api:module-graph} rewrites
 * the block (the test then writes instead of comparing); {@link ModularityGateTest} holds the code to the declarations.
 */
class ModuleGraphGateTest {

    private static final Path GUIDE = Path.of("../../docs/architecture/api.md");
    private static final String WRITE_PROPERTY = "modulegraph.write";
    private static final String START = "<!-- module-graph:start -->";
    private static final String END = "<!-- module-graph:end -->";
    private static final String MODULE_PREFIX = "module.";
    private static final String LIBRARY_PREFIX = "platform.";
    private static final String OMITTED_TARGET = "platform.web";

    private static final ApplicationModules MODULES = ApplicationModules.of(ApiApplication.class);

    @Test
    void theGuideHoldsOneModuleGraphBlock() throws IOException {
        List<String> lines = guideLines();

        assertThat(positionsOf(lines, START))
                .as("%s holds the line %s once: `mise api:module-graph` fills the block it opens", GUIDE, START)
                .hasSize(1);
        assertThat(positionsOf(lines, END))
                .as("%s holds the line %s once: `mise api:module-graph` fills the block it closes", GUIDE, END)
                .hasSize(1);
        assertThat(lines.indexOf(START))
                .as("%s comes before %s in %s", START, END, GUIDE)
                .isLessThan(lines.indexOf(END));
    }

    @Test
    void theModuleGraphOfTheGuideIsTheOneTheModulesDeclare() throws IOException {
        List<String> lines = guideLines();
        int start = lines.indexOf(START);
        int end = lines.indexOf(END);
        List<String> graph = render();

        assertThat(start)
                .as("%s holds the lines %s then %s: `mise api:module-graph` fills the block between them", GUIDE,
                        START, END)
                .isNotNegative()
                .isLessThan(end);

        if (Boolean.getBoolean(WRITE_PROPERTY)) {
            List<String> rewritten = new ArrayList<>(lines.subList(0, start + 1));
            rewritten.addAll(graph);
            rewritten.addAll(lines.subList(end, lines.size()));
            Files.writeString(GUIDE, String.join("\n", rewritten), StandardCharsets.UTF_8);

            return;
        }

        assertThat(lines.subList(start + 1, end))
                .as("the module graph of %s is not the one the modules declare: `mise api:module-graph` rewrites it",
                        GUIDE)
                .containsExactlyElementsOf(graph);
    }

    // Split on the line feed alone, keeping the last empty element: a rewrite changes nothing outside the block.
    private static List<String> guideLines() throws IOException {
        assertThat(GUIDE).as("%s is missing: it holds the module graph", GUIDE).exists();

        return Arrays.asList(Files.readString(GUIDE, StandardCharsets.UTF_8).split("\n", -1));
    }

    private static List<Integer> positionsOf(List<String> lines, String marker) {
        return IntStream.range(0, lines.size()).filter(index -> lines.get(index).equals(marker)).boxed().toList();
    }

    private static List<String> render() {
        List<String> graph = new ArrayList<>(List.of(
                "```mermaid",
                "flowchart LR",
                "  accTitle: Dependencies between the modules of the API",
                "  accDescr: Each arrow goes from a module to a module or library it declares in allowedDependencies, "
                        + "labelled with the named interfaces it reaches; arrows to platform.web are left out.",
                "  subgraph modules[\"module\"]"));
        graph.addAll(nodes(MODULE_PREFIX, ""));
        graph.add("  end");
        graph.add("  subgraph libraries[\"platform\"]");
        graph.addAll(nodes(LIBRARY_PREFIX, LIBRARY_PREFIX));
        graph.add("  end");
        edges().forEach((pair, names) -> graph.add(edge(pair, names)));
        graph.add("```");

        return graph;
    }

    private static List<String> nodes(String prefix, String labelPrefix) {
        return identifiers().stream()
                .filter(identifier -> identifier.startsWith(prefix))
                .map(identifier -> "    %s[\"%s%s\"]".formatted(nodeId(identifier), labelPrefix,
                        identifier.substring(prefix.length())))
                .toList();
    }

    private static SortedSet<String> identifiers() {
        SortedSet<String> identifiers = new TreeSet<>();
        MODULES.forEach(module -> identifiers.add(identifierOf(module)));

        return identifiers;
    }

    /**
     * Each declared pair of source and target, keyed by the source then the target identifier, with the names of the
     * interfaces it reaches: an empty set when the pair reaches the whole module only.
     */
    private static Map<List<String>, SortedSet<String>> edges() {
        Map<List<String>, SortedSet<String>> edges = new TreeMap<>(ModuleGraphGateTest::comparePairs);

        for (ApplicationModule module : MODULES) {
            for (AllowedDependency dependency : module.getAllowedDependencies(MODULES)) {
                String target = identifierOf(dependency.getTargetModule());

                if (target.equals(OMITTED_TARGET)) {
                    continue;
                }

                SortedSet<String> names = edges.computeIfAbsent(List.of(identifierOf(module), target),
                        pair -> new TreeSet<>());
                Optional.ofNullable(dependency.getTargetNamedInterface())
                        .filter(NamedInterface::isNamed)
                        .ifPresent(named -> names.add(named.getName()));
            }
        }

        return edges;
    }

    private static int comparePairs(List<String> left, List<String> right) {
        int bySource = left.get(0).compareTo(right.get(0));

        return bySource != 0 ? bySource : left.get(1).compareTo(right.get(1));
    }

    private static String edge(List<String> pair, SortedSet<String> names) {
        String source = nodeId(pair.get(0));
        String target = nodeId(pair.get(1));

        if (names.isEmpty()) {
            return "  %s --> %s".formatted(source, target);
        }

        return "  %s -- \"%s\" --> %s".formatted(source, String.join(", ", names), target);
    }

    private static String identifierOf(ApplicationModule module) {
        return module.getIdentifier().toString();
    }

    private static String nodeId(String identifier) {
        return identifier.replace('.', '_');
    }
}
