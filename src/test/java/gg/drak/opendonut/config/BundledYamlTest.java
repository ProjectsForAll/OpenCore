package gg.drak.opendonut.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/** Every bundled YAML file parses, with duplicate keys treated as errors. */
class BundledYamlTest {
    private static final Path RESOURCES = Path.of("src", "main", "resources");

    @TestFactory
    Stream<DynamicTest> everyBundledYamlParses() throws IOException {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(RESOURCES)) {
            files = walk.filter(path -> path.toString().endsWith(".yml")).toList();
        }
        assertFalse(files.isEmpty(), "no YAML files found under " + RESOURCES.toAbsolutePath());
        return files.stream().map(path -> DynamicTest.dynamicTest(RESOURCES.relativize(path).toString(), () -> {
            LoaderOptions options = new LoaderOptions();
            options.setAllowDuplicateKeys(false);
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                assertNotNull(new Yaml(new SafeConstructor(options)).load(reader), path + " is empty");
            }
        }));
    }
}
