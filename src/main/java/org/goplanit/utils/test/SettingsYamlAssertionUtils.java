package org.goplanit.utils.test;

import org.goplanit.utils.exceptions.ProblemsRunTimeException;
import org.goplanit.utils.misc.FileUtils;
import org.goplanit.utils.problem.Problem;
import org.goplanit.utils.settings.SettingsFileContentType;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.YamlWriteSettingsSupport;
import org.goplanit.utils.settings.problem.SettingsProblemKind;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Checks of the YAML settings files a converter's settings write, and of the problems a
 * {@link ProblemsRunTimeException} holds when making settings throws it, shipped for the tests of every converter
 * <p>
 * A converter's tests hold two settings files per kind of settings: every key not at its default, and the global
 * defaults. These checks make settings from such a file, or at their defaults, write them out and compare the lines
 * written with those of the file, so a key added, renamed, or given another default or description fails a test until
 * the file is updated. A reset is checked against settings made new, so a key a reset misses fails too. A test of a
 * mistake in a file checks the problems the exception holds instead. The checks fail with an {@link AssertionError},
 * so the library needs no test framework, and a JUnit test calls them as any other assertion.
 * </p>
 * <p>
 * Each file is written under the name of the file it is compared with, in a folder of its own named after the check,
 * such as {@code every_key/}. A key naming the file of nested settings of another header is written as the name of the
 * file written followed by the key, so the kept file names its nested settings' files the same way, such as
 * {@code network: reader_every_key_not_default_network.yaml}, and every file written names them alike.
 * </p>
 *
 * @author markr
 */
public final class SettingsYamlAssertionUtils {

  /**
   * a line at the top level of a settings file giving a folder to write to, such as {@code outputDirectory: out} or
   * {@code diagnosticsOutputDirectory: diagnostics}: its key, then its folder
   */
  private static final Pattern OUTPUT_DIRECTORY_LINE = Pattern.compile("^(outputDirectory|\\w+OutputDirectory): (.+)$");

  /** Default constructor. */
  public SettingsYamlAssertionUtils() {
  }

  /**
   * Verify the lines of a file written are those expected
   *
   * @param expectedLines of the file
   * @param writtenFile to read
   * @param whatWasWritten said in the failure, such as "Every key"
   * @param file the lines are expected of, named in the failure
   * @throws IOException when the file written cannot be read
   * @throws AssertionError when the lines differ
   */
  private static void assertLinesWritten(
      List<String> expectedLines, Path writtenFile, String whatWasWritten, Path file) throws IOException {
    var writtenLines = Files.readAllLines(writtenFile);
    if (!expectedLines.equals(writtenLines)) {
      throw new AssertionError(String.format("%s written differs from %s%nexpected:%n%s%nwritten:%n%s",
          whatWasWritten, file.getFileName(), String.join(System.lineSeparator(), expectedLines),
          String.join(System.lineSeparator(), writtenLines)));
    }
  }

  /**
   * Verify settings made again from a file written write every key as expected, so writing the file lost nothing
   *
   * @param fromYaml makes the settings from sources
   * @param writtenFile to make the settings from again
   * @param expectedLines of the file of every key
   * @param whatWasWritten said in the failure, such as "Every key, of settings made again from a file without
   *     descriptions"
   * @param file the lines are expected of, named in the failure
   * @throws IOException when a file cannot be written or read
   * @throws AssertionError when the lines differ
   */
  private static void assertEveryKeyWrittenBySettingsMadeAgainFrom(
      Function<List<SettingsSource>, ? extends YamlWriteSettingsSupport> fromYaml,
      Path writtenFile,
      List<String> expectedLines,
      String whatWasWritten,
      Path file) throws IOException {
    var madeAgain = fromYaml.apply(List.of(SettingsSource.ofFile(writtenFile)));
    var writtenFolder = writtenFile.getParent();
    var everyKeyAgain = writtenFolder.resolveSibling(writtenFolder.getFileName() + "_every_key_again")
        .resolve(writtenFile.getFileName());
    madeAgain.writeToYamlFile(everyKeyAgain, SettingsFileContentType.ALL_KEYS, true);
    assertLinesWritten(expectedLines, everyKeyAgain, whatWasWritten, file);
  }

  /**
   * Settings made from a file of every key not at its default write that file again: with every key, with the keys
   * differing from the defaults, which are all of them, and when made again from the files they write without
   * descriptions and with the defaults in the descriptions
   *
   * @param fromYaml makes the settings from sources
   * @param everyKeyNotDefaultFile to make the settings from
   * @param folder to write the files to
   * @throws IOException when a file cannot be written or read
   * @throws AssertionError when a file written differs
   */
  public static void assertFileWrittenAgainBySettingsMadeFromIt(
      Function<List<SettingsSource>, ? extends YamlWriteSettingsSupport> fromYaml, Path everyKeyNotDefaultFile,
      Path folder) throws IOException {
    /* a relative folder to write to is written in full, as the loader reads it against the folder of the file */
    var expectedLines = Files.readAllLines(everyKeyNotDefaultFile).stream()
        .map(line -> {
          var outputDirectoryLine = OUTPUT_DIRECTORY_LINE.matcher(line);
          return !outputDirectoryLine.matches() ? line : outputDirectoryLine.group(1) + ": " +
              FileUtils.resolveAgainstFolder(outputDirectoryLine.group(2), everyKeyNotDefaultFile.getParent());
        })
        .collect(Collectors.toList());
    var settings = fromYaml.apply(List.of(SettingsSource.ofFile(everyKeyNotDefaultFile)));
    var fileName = everyKeyNotDefaultFile.getFileName();

    var everyKey = folder.resolve("every_key").resolve(fileName);
    settings.writeToYamlFile(everyKey, SettingsFileContentType.ALL_KEYS, true);
    assertLinesWritten(expectedLines, everyKey, "Every key", everyKeyNotDefaultFile);

    var keysDiffering = folder.resolve("keys_differing").resolve(fileName);
    settings.writeToYamlFile(keysDiffering, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, true);
    assertLinesWritten(expectedLines, keysDiffering, "The keys differing from the defaults", everyKeyNotDefaultFile);

    var withoutDescriptions = folder.resolve("without_descriptions").resolve(fileName);
    settings.writeToYamlFile(withoutDescriptions, SettingsFileContentType.ALL_KEYS, false);
    assertEveryKeyWrittenBySettingsMadeAgainFrom(fromYaml, withoutDescriptions, expectedLines,
        "Every key, of settings made again from a file without descriptions", everyKeyNotDefaultFile);

    var withDefaults = folder.resolve("with_defaults").resolve(fileName);
    settings.writeToYamlFile(withDefaults, SettingsFileContentType.ALL_KEYS, true, true);
    assertEveryKeyWrittenBySettingsMadeAgainFrom(fromYaml, withDefaults, expectedLines,
        "Every key, of settings made again from a file with the defaults in its descriptions", everyKeyNotDefaultFile);
  }

  /**
   * Settings at their defaults write their full defaults file, with every key at its global default, and so do
   * settings made from that file. It is written as one file, every nested settings with its keys inline, as the full
   * defaults files shipped with each converter are, so the file holds every key and names no other file
   *
   * @param fromYaml makes the settings from sources
   * @param atDefaults the settings at their defaults
   * @param defaultsFile the full defaults file expected to be written
   * @param folder to write the files to
   * @throws IOException when a file cannot be written or read
   * @throws AssertionError when a file written differs
   */
  public static void assertFileWrittenBySettingsAtTheirDefaults(
      Function<List<SettingsSource>, ? extends YamlWriteSettingsSupport> fromYaml, YamlWriteSettingsSupport atDefaults,
      Path defaultsFile, Path folder) throws IOException {
    var expectedLines = Files.readAllLines(defaultsFile);

    var atDefaultsFile = folder.resolve("at_defaults").resolve(defaultsFile.getFileName());
    atDefaults.writeToYamlFile(atDefaultsFile, SettingsFileContentType.ALL_KEYS, true, false, true);
    assertLinesWritten(expectedLines, atDefaultsFile, "Every key at its default", defaultsFile);

    var madeAgain = fromYaml.apply(List.of(SettingsSource.ofFile(defaultsFile)));
    var madeAgainFile = folder.resolve("made_again").resolve(defaultsFile.getFileName());
    madeAgain.writeToYamlFile(madeAgainFile, SettingsFileContentType.ALL_KEYS, true, false, true);
    assertLinesWritten(expectedLines, madeAgainFile, "Every key, of settings made from the file", defaultsFile);
  }

  /**
   * Settings made from a file of every key not at its default, then reset, write every key as settings made new do, so
   * a reset puts back every key a user can change. Settings made new are given rather than a file, as a reset keeps
   * what only a constructor sets, such as a country whose defaults the settings are made with
   *
   * @param <S> the type of the settings
   * @param fromYaml makes the settings from sources
   * @param reset resets the settings, such as {@code NetworkWriterSettings::reset}
   * @param everyKeyNotDefaultFile to make the settings from
   * @param madeNew settings made new, with what only a constructor sets as the file gives it
   * @param folder to write the files to
   * @throws IOException when a file cannot be written or read
   * @throws AssertionError when the files written differ
   */
  public static <S extends YamlWriteSettingsSupport> void assertResetGivesSettingsAsMadeNew(
      Function<List<SettingsSource>, S> fromYaml, Consumer<? super S> reset, Path everyKeyNotDefaultFile,
      YamlWriteSettingsSupport madeNew, Path folder) throws IOException {
    var madeNewFile = folder.resolve("made_new").resolve(everyKeyNotDefaultFile.getFileName());
    madeNew.writeToYamlFile(madeNewFile, SettingsFileContentType.ALL_KEYS, true);

    var settings = fromYaml.apply(List.of(SettingsSource.ofFile(everyKeyNotDefaultFile)));
    reset.accept(settings);
    var resetFile = folder.resolve("reset").resolve(everyKeyNotDefaultFile.getFileName());
    settings.writeToYamlFile(resetFile, SettingsFileContentType.ALL_KEYS, true);
    assertLinesWritten(Files.readAllLines(madeNewFile), resetFile,
        "Every key after a reset of the settings made from " + everyKeyNotDefaultFile.getFileName(), madeNewFile);
  }

  /**
   * Run code expected to throw a {@link ProblemsRunTimeException}, such as making settings from a file with a mistake,
   * and give the settings problems the exception holds. Making settings throws that exception, holding every problem
   * found in the sources, so a test of a mistake checks those problems.
   * <p>
   * It does what JUnit's
   * {@code assertThrows(ProblemsRunTimeException.class, ...).getProblems(SettingsProblemKind.class)} does, so the
   * library needs no test framework; a JUnit test can call it as any other assertion, the
   * {@link AssertionError} failing the test. Any other exception the code throws is passed on.
   * </p>
   *
   * @param makeSettings the code expected to throw, such as {@code () -> factory.createFromYaml(sources)}
   * @return the settings problems the exception holds
   * @throws AssertionError when the code throws nothing
   */
  public static List<Problem<SettingsProblemKind>> assertThrowsSettingsProblems(Runnable makeSettings) {
    try {
      makeSettings.run();
    } catch (ProblemsRunTimeException e) {
      return e.getProblems(SettingsProblemKind.class);
    }
    throw new AssertionError("No ProblemsRunTimeException was thrown, one was expected");
  }

  /**
   * Run code expected to throw a {@link ProblemsRunTimeException} holding exactly one problem, of the kind given, as
   * making settings from a file with one mistake does, and give that problem, for a test to check where it was found.
   * As {@link #assertThrowsSettingsProblems(Runnable)}, a JUnit test can call it as any other assertion
   *
   * @param kind of the problem
   * @param makeSettings the code expected to throw
   * @return the problem
   * @throws AssertionError when the code throws nothing, or the exception holds more problems or one of another kind
   */
  public static Problem<SettingsProblemKind> assertThrowsOneSettingsProblem(
      SettingsProblemKind kind,
      Runnable makeSettings) {
    var problems = assertThrowsSettingsProblems(makeSettings);
    if (problems.size() != 1 || problems.get(0).getKind() != kind) {
      throw new AssertionError(String.format("Expected one settings problem of kind %s, the exception holds %s",
          kind, problems));
    }
    return problems.get(0);
  }
}
