package gg.drak.opendonut.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Every bundled YAML file parses, with duplicate keys treated as errors, and no key is a
 * boolean. YAML 1.1 reads bare keys such as {@code on}, {@code off}, {@code yes} and
 * {@code no} as booleans, so Bukkit stores them as {@code true}/{@code false} and a lookup
 * by the written name finds nothing. Covers the resources of every subproject, since each
 * edition bundles its own copies.
 */
class BundledYamlTest {
    /** The repository root; tests run from this subproject's directory. */
    private static final Path ROOT = Path.of("..");
    private static final List<String> PROJECTS = List.of("common", "simple", "essentials", "lobby", "libs");

    @TestFactory
    Stream<DynamicTest> everyBundledYamlParses() throws IOException {
        List<Path> files = new ArrayList<>();
        for (String project : PROJECTS) {
            Path resources = ROOT.resolve(project).resolve(Path.of("src", "main", "resources"));
            if (!Files.isDirectory(resources)) {
                continue;
            }
            try (Stream<Path> walk = Files.walk(resources)) {
                files.addAll(walk.filter(path -> path.toString().endsWith(".yml")).toList());
            }
        }
        assertFalse(files.isEmpty(), "no YAML files found under " + ROOT.toAbsolutePath());
        return files.stream().map(path -> DynamicTest.dynamicTest(ROOT.relativize(path).toString(), () -> {
            LoaderOptions options = new LoaderOptions();
            options.setAllowDuplicateKeys(false);
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                Object root = new Yaml(new SafeConstructor(options)).load(reader);
                assertNotNull(root, path + " is empty");
                assertNoBooleanKeys(root, "", path);
            }
        }));
    }

    private static void assertNoBooleanKeys(Object node, String at, Path file) {
        if (node instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String path = at.isEmpty() ? String.valueOf(entry.getKey()) : at + "." + entry.getKey();
                assertFalse(entry.getKey() instanceof Boolean, file + ": key " + path
                        + " is read as a boolean; rename it or quote it");
                assertNoBooleanKeys(entry.getValue(), path, file);
            }
        } else if (node instanceof List<?> list) {
            list.forEach(item -> assertNoBooleanKeys(item, at, file));
        }
    }
}
