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
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Every bundled YAML file parses, with duplicate keys treated as errors. Covers the
 * resources of every subproject, since each edition bundles its own copies.
 */
class BundledYamlTest {
    /** The repository root; tests run from this subproject's directory. */
    private static final Path ROOT = Path.of("..");
    private static final List<String> PROJECTS = List.of("common", "simple", "essentials", "libs");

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
                assertNotNull(new Yaml(new SafeConstructor(options)).load(reader), path + " is empty");
            }
        }));
    }
}
