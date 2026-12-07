package io.github.org4j.gradle.conventions;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NoVarTest {

  @TempDir Path build;

  @BeforeEach
  void aBuildOnOrg4jJava() throws IOException {
    write(
        "settings.gradle",
        """
        dependencyResolutionManagement {
            versionCatalogs { create('libs') { from(files('%s')) } }
        }
        """
            .formatted(System.getProperty("catalog")));
    write("build.gradle", "plugins { id 'io.github.org4j.java' }\n");
  }

  @Test
  void aVarLocalLoopVariableOrLambdaParameterFailsTheBuild() throws IOException {
    write(
        "src/main/java/demo/Payment.java",
        """
        package demo;

        import java.util.List;
        import java.util.function.BiFunction;

        class Payment {
          long total(List<Long> amounts) {
            var sum = 0L;
            for (final var amount : amounts) {
              sum += amount;
            }
            BiFunction<Long, Long, Long> add = (var a, var b) -> a + b;
            return add.apply(sum, 0L);
          }
        }
        """);
    write(
        "src/test/java/demo/PaymentTest.java",
        """
        package demo;

        class PaymentTest {
          void counts() {
            for (var i = 0; i < 3; i++) {}
          }
        }
        """);

    String output = runner().buildAndFail().getOutput();

    assertTrue(output.contains("`var` in "), output);
    assertTrue(output.contains("write each variable's type instead"), output);
    assertTrue(output.contains("src/main/java/demo/Payment.java:8: var sum"), output);
    assertTrue(output.contains("src/main/java/demo/Payment.java:9: var amount"), output);
    assertTrue(output.contains("src/main/java/demo/Payment.java:12: var a"), output);
    assertTrue(output.contains("src/main/java/demo/Payment.java:12: var b"), output);
    assertTrue(output.contains("src/test/java/demo/PaymentTest.java:5: var i"), output);
  }

  @Test
  void checkRunsIt() throws IOException {
    write(
        "src/main/java/demo/Cards.java",
        """
        package demo;

        class Cards {
          int count() {
            var count = 1;
            return count;
          }
        }
        """);

    BuildResult result =
        GradleRunner.create()
            .withProjectDir(build.toFile())
            .withPluginClasspath()
            .withArguments("check", "--dry-run")
            .build();

    assertTrue(result.getOutput().contains(":verifyNoVar SKIPPED"), result.getOutput());
  }

  @Test
  void explicitTypesAndTheWordVarInStringsAndCommentsPass() throws IOException {
    write(
        "src/main/java/demo/Otp.java",
        """
        package demo;

        /** Never var otp = issue(); the type is spelled out. */
        class Otp {
          // var code = "1234"; was the old style
          static final String VAR = "var code = issue();";
          static final char V = 'v';

          /*
           * var attempts = 3;
           */
          int attempts(int var) {
            String block = \"""
                var inside = "a text block";
                \""";
            int[] vars = {var};
            String varName = "var x";
            return var + vars.length + block.length() + varName.length();
          }
        }
        """);

    BuildResult result = runner().build();

    assertTrue(result.getOutput().contains("BUILD SUCCESSFUL"), result.getOutput());
    assertFalse(result.getOutput().contains("`var` in "), result.getOutput());
  }

  private GradleRunner runner() {
    return GradleRunner.create()
        .withProjectDir(build.toFile())
        .withPluginClasspath()
        .withArguments("verifyNoVar");
  }

  private void write(String path, String content) throws IOException {
    Path file = build.resolve(path);
    Files.createDirectories(file.getParent());
    Files.writeString(file, content);
  }
}
