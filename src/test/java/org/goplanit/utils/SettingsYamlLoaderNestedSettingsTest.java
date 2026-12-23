package org.goplanit.utils;

import org.goplanit.utils.settings.problem.SettingsProblemKind;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.test.SettingsYamlAssertionUtils;
import org.goplanit.utils.unit.DurationWithUnit;
import org.goplanit.utils.unit.Unit;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Tests of {@link SettingsYamlLoader} on nested settings: settings made from the files their keys name, or from keys
 * given inline, one test per scenario of the settings-config-files spec, on the settings classes of
 * {@link SettingsTestFixtures}
 *
 * @author markr
 */
public class SettingsYamlLoaderNestedSettingsTest extends SettingsTestFixtures {

  /**
   * Nested settings are made from the file their key names, a relative path read against the folder of the file naming
   * it
   */
  @Test
  public void testNestedSettingsFromTheFileTheirKeyNames() throws IOException {
    flatFile("run/nested/network.yaml", "outputDirectory: out\nremoveDangling: false\n");
    var holder = createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderSettings.class,
        flatFile("run/holder.yaml", "network: nested/network.yaml\n"));
    assertEquals("out", holder.getNetwork().getOutputDirectory());
    assertFalse(holder.getNetwork().isRemoveDangling());
  }

  /** Nested settings no source names keep their defaults */
  @Test
  public void testNestedSettingsNotNamedKeepTheirDefaults() throws IOException {
    flatFile("run/network.yaml", "outputDirectory: out\nfileName: roads.xml\n");
    var holder = createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderSettings.class,
        flatFile("run/holder.yaml", "network: network.yaml\n"));
    var defaults = new TestFlatSettings();
    assertEquals(defaults.getOutputDirectory(), holder.getZoning().getOutputDirectory());
    assertEquals(defaults.getFileName(), holder.getZoning().getFileName());
  }

  /** A named file that is missing, or headed for other settings, is one problem, found in that file */
  @Test
  public void testNamedFileMissingOrOfOtherSettingsIsAProblem() throws IOException {
    var namingMissing = flatFile("a/holder.yaml", "zoning: none.yaml\n");
    var missing = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.FILE_NOT_READ,
        () -> createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderSettings.class, namingMissing));
    assertEquals(SettingsSource.ofFile(tempDir.resolve("a/none.yaml")).getDescription(), missing.getSource());

    var otherSettings = file("b/zoning.yaml", "test:\n  name: x\n");
    var namingOther = flatFile("b/holder.yaml", "zoning: zoning.yaml\n");
    var otherHeader = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.WRONG_HEADER,
        () -> createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderSettings.class, namingOther));
    assertEquals(otherSettings.getDescription(), otherHeader.getSource());
  }

  /** Files naming each other in a loop are one problem, found in the file naming back, and no settings are made */
  @Test
  public void testFilesNamingEachOtherIsAProblem() throws IOException {
    var namingBack = flatFile("b.yaml", "next: a.yaml\n");
    var first = flatFile("a.yaml", "next: b.yaml\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.FILE_REFERENCE_LOOP,
        () -> createFromSources(FLAT_TEST_SCHEMA, TestFlatChainSettings.class, first));
    assertEquals(namingBack.getDescription(), problem.getSource());
  }

  /**
   * Nested settings named by a list of files are made from each in the order listed, as stacked sources are, so where
   * two set the same key the later wins, and a list of one file names that file
   */
  @Test
  public void testNestedSettingsFromAListOfFiles() throws IOException {
    flatFile("run/shared.yaml", "outputDirectory: shared\nfileName: shared.xml\n");
    flatFile("run/network.yaml", "outputDirectory: own\nremoveDangling: false\n");
    var holder = createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderSettings.class,
        flatFile("run/holder.yaml", "network: [shared.yaml, network.yaml]\nzoning: [shared.yaml]\n"));
    assertEquals("own", holder.getNetwork().getOutputDirectory());
    assertEquals("shared.xml", holder.getNetwork().getFileName());
    assertFalse(holder.getNetwork().isRemoveDangling());
    assertEquals("shared", holder.getZoning().getOutputDirectory());
    assertEquals("shared.xml", holder.getZoning().getFileName());
  }

  /** A file a key giving nested settings names can itself name files at its top level, applied before its own keys */
  @Test
  public void testNestedSettingsFileNamingFilesAtItsTopLevel() throws IOException {
    flatFile("run/shared.yaml", "outputDirectory: shared\nfileName: shared.xml\nremoveDangling: true\n");
    flatFile("run/network.yaml", "settingsFiles: shared.yaml\nremoveDangling: false\n");
    var holder = createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderSettings.class,
        flatFile("run/holder.yaml", "network: network.yaml\n"));
    assertEquals("shared", holder.getNetwork().getOutputDirectory());
    assertEquals("shared.xml", holder.getNetwork().getFileName());
    assertFalse(holder.getNetwork().isRemoveDangling());
  }

  /** A file in a list naming back the file naming the list is one problem, found in that file */
  @Test
  public void testLoopThroughAFileInAListIsAProblem() throws IOException {
    flatFile("shared.yaml", "outputDirectory: out\n");
    var namingBack = flatFile("b.yaml", "next: a.yaml\n");
    var first = flatFile("a.yaml", "next: [shared.yaml, b.yaml]\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.FILE_REFERENCE_LOOP,
        () -> createFromSources(FLAT_TEST_SCHEMA, TestFlatChainSettings.class, first));
    assertEquals(namingBack.getDescription(), problem.getSource());
  }

  /** An entry of a list that is neither the path of a file nor keys given inline is a problem of that entry */
  @Test
  public void testEntryOfAListThatIsNeitherPathNorKeysIsAProblem() throws IOException {
    flatFile("run/network.yaml", "outputDirectory: out\n");
    var holderFile = flatFile("run/holder.yaml", "network: [network.yaml, [network.yaml]]\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.WRONG_TYPE,
        () -> createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderSettings.class, holderFile));
    assertEquals("network[1]", problem.getSubject());
  }

  /**
   * Nested settings giving a schema of another header are made from the file their key names under that header, read
   * with that schema, so its value converters apply
   */
  @Test
  public void testNestedSettingsOfAnotherHeaderFromTheFileTheirKeyNames() throws IOException {
    writeFile("run/value_types.yaml",
        "planitValueTypeTestSettings: 1\ntimePeriodDuration: {value: 30, unit: MINUTE}\n");
    var holder = createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderOfValueTypeSettings.class,
        flatFile("run/holder.yaml", "valueTypes: value_types.yaml\n"));
    assertEquals(DurationWithUnit.of(30, Unit.MINUTE), holder.getValueTypes().getTimePeriodDuration());
  }

  /**
   * Nested settings giving a schema of another header that fill a section of it take keys given inline as a file of
   * their own holds them below its header: the keys at its top level, and its section, as nothing else gives the keys
   * at their top level. A key of the section at the top level of the inline keys is a problem of that key, as a key
   * unknown at the top level of keys given inline for flat nested settings is
   */
  @Test
  public void testNestedSettingsOfAnotherHeaderFillingASectionFromInlineKeys() throws IOException {
    var holder = createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderOfSectionSettings.class,
        flatFile("run/holder.yaml", "network:\n  range: {min: 1, max: 5}\n  network:\n    name: inline\n"));
    assertEquals(new TestRange(1, 5), holder.getNetwork().getRange());
    assertEquals("inline", holder.getNetwork().getName());

    var holderFile = flatFile("run/misplaced.yaml", "network:\n  name: inline\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_KEY,
        () -> createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderOfSectionSettings.class, holderFile));
    assertEquals("name", problem.getSubject());
  }

  /**
   * A file of nested settings of another header, headed as the file naming it, is one problem, found in that file, as
   * a file of any other header is
   */
  @Test
  public void testNestedSettingsFileWithTheNamingFilesHeaderIsAProblem() throws IOException {
    var valueTypes = flatFile("run/value_types.yaml", "timePeriodDuration: {value: 30, unit: MINUTE}\n");
    var holderFile = flatFile("run/holder.yaml", "valueTypes: value_types.yaml\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.WRONG_HEADER,
        () -> createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderOfValueTypeSettings.class, holderFile));
    assertEquals(valueTypes.getDescription(), problem.getSource());
  }

  /**
   * Settings filling a section take the keys naming the files of their nested settings inside that section: one file,
   * or a list applied in order, each read as the nested settings would be on their own, its top level keys and its
   * section filling them
   */
  @Test
  public void testFilesNamedInsideASection() throws IOException {
    writeFile("run/base.yaml", TOP_LEVEL_HEADER + "range: {min: 1, max: 5}\nnetwork:\n  name: base\n");
    writeFile("run/network.yaml", TOP_LEVEL_HEADER + "network:\n  name: own\n");
    writeFile("run/transport.yaml", TOP_LEVEL_HEADER + "range: {min: 2, max: 3}\n");
    var intermodal = createFromSources(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class,
        writeFile("run/intermodal.yaml",
            TOP_LEVEL_HEADER + "intermodal:\n  network: [base.yaml, network.yaml]\n  transport: transport.yaml\n"));
    assertEquals("own", intermodal.getNetwork().getName());
    assertEquals(1, intermodal.getNetwork().getRange().getMin());
    assertEquals(2, intermodal.getTransport().getRange().getMin());
  }

  /** A key naming a file, given at the top level of settings filling a section, is a problem naming the key */
  @Test
  public void testFileNamedAtTheTopLevelOfSettingsFillingASectionIsAProblem() throws IOException {
    writeFile("run/network.yaml", TOP_LEVEL_HEADER + "network:\n  name: own\n");
    var naming = writeFile("run/intermodal.yaml", TOP_LEVEL_HEADER + "network: network.yaml\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_KEY,
        () -> createFromSources(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class, naming));
    assertEquals("network", problem.getSubject());
  }

  /** A file named inside a section that is missing is one problem, found in that file */
  @Test
  public void testFileNamedInsideASectionMissingIsAProblem() throws IOException {
    var naming = writeFile("run/intermodal.yaml", TOP_LEVEL_HEADER + "intermodal:\n  network: none.yaml\n");
    var missing = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.FILE_NOT_READ,
        () -> createFromSources(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class, naming));
    assertEquals(SettingsSource.ofFile(tempDir.resolve("run/none.yaml")).getDescription(), missing.getSource());
  }

  /** Sources naming files inside a section, stacked, each apply their files in turn to the same nested settings */
  @Test
  public void testStackedSourcesEachApplyTheFilesTheyName() throws IOException {
    writeFile("run/base.yaml", TOP_LEVEL_HEADER + "range: {min: 1, max: 5}\nnetwork:\n  name: base\n");
    writeFile("run/own.yaml", TOP_LEVEL_HEADER + "network:\n  name: own\n");
    var intermodal = createFromSources(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class,
        writeFile("run/intermodal.yaml", TOP_LEVEL_HEADER + "intermodal:\n  network: base.yaml\n"),
        writeFile("run/added.yaml", TOP_LEVEL_HEADER + "intermodal:\n  network: own.yaml\n"));
    assertEquals("own", intermodal.getNetwork().getName());
    assertEquals(1, intermodal.getNetwork().getRange().getMin());
  }

  /** A value the constructor of nested settings takes, given again in their named file, is accepted when the same */
  @Test
  public void testConstructorValueRepeatedInANamedFileTheSame() throws IOException {
    writeFile("run/network.yaml", TOP_LEVEL_HEADER + "country: Australia\nnetwork:\n  name: own\n");
    var intermodal = createFromSources(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class,
        writeFile("run/intermodal.yaml",
            TOP_LEVEL_HEADER + "country: Australia\nintermodal:\n  network: network.yaml\n"));
    assertEquals("Australia", intermodal.getNetwork().getCountry());
    assertEquals("own", intermodal.getNetwork().getName());
  }

  /**
   * A value the constructor of nested settings takes, given in their named file other than the one they were made with,
   * or where they were made with none, is one problem, found in that file
   */
  @Test
  public void testConstructorValueInANamedFileOtherThanMadeWithIsAProblem() throws IOException {
    var otherCountry = writeFile("a/network.yaml", TOP_LEVEL_HEADER + "country: Germany\n");
    var namingOther = writeFile("a/intermodal.yaml",
        TOP_LEVEL_HEADER + "country: Australia\nintermodal:\n  network: network.yaml\n");
    var other = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.VALUE_REFUSED,
        () -> createFromSources(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class, namingOther));
    assertEquals(otherCountry.getDescription(), other.getSource());
    assertEquals("country", other.getSubject());

    var onlyThere = writeFile("b/network.yaml", TOP_LEVEL_HEADER + "country: Germany\n");
    var namingWithout = writeFile("b/intermodal.yaml", TOP_LEVEL_HEADER + "intermodal:\n  network: network.yaml\n");
    var without = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.VALUE_REFUSED,
        () -> createFromSources(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class, namingWithout));
    assertEquals(onlyThere.getDescription(), without.getSource());
  }

  /** Nested settings filling a section take the keys of that section given inline, in place of the path of a file */
  @Test
  public void testNestedSettingsGivenInlineInsideASection() {
    var intermodal = createFromText(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class,
        "intermodal:\n  network:\n    name: inline\n");
    assertEquals("inline", intermodal.getNetwork().getName());
  }

  /** Nested settings filling no section take the keys of their file given inline */
  @Test
  public void testNestedSettingsFillingNoSectionGivenInline() {
    var holder = createFromText(FLAT_TEST_SCHEMA, TestFlatHolderSettings.class,
        "network: {outputDirectory: out, removeDangling: false}\n");
    assertEquals("out", holder.getNetwork().getOutputDirectory());
    assertFalse(holder.getNetwork().isRemoveDangling());
  }

  /** A list holds files and keys given inline alike, applied in the order listed, the later winning */
  @Test
  public void testInlineKeysAndFilesInOneListApplyInOrder() throws IOException {
    writeFile("run/base.yaml", TOP_LEVEL_HEADER + "range: {min: 1, max: 5}\nnetwork:\n  name: base\n");
    var intermodal = createFromSources(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class,
        writeFile("run/intermodal.yaml",
            TOP_LEVEL_HEADER + "intermodal:\n  network: [base.yaml, {name: inline}]\n"));
    assertEquals("inline", intermodal.getNetwork().getName());
    assertEquals(1, intermodal.getNetwork().getRange().getMin());
  }

  /** Keys given inline are those of the section: a key of the top level given inline is a problem naming its path */
  @Test
  public void testTopLevelKeyGivenInlineIsAProblem() {
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_KEY,
        () -> createFromText(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class,
            "intermodal:\n  network:\n    range: {min: 1, max: 5}\n"));
    assertEquals("intermodal.network.range", problem.getSubject());
  }

  /**
   * A key the nested settings share, given at the top level of settings filling a section, applies to each of them
   * before the files and keys inside the section, so a file named for one gives it another value
   */
  @Test
  public void testKeySharedByTheNestedSettingsAtTheTopLevelAppliesToEach() throws IOException {
    writeFile("run/network.yaml", TOP_LEVEL_HEADER + "range: {min: 2, max: 3}\nnetwork:\n  name: own\n");
    var intermodal = createFromSources(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class,
        writeFile("run/intermodal.yaml",
            TOP_LEVEL_HEADER + "range: {min: 1, max: 5}\nintermodal:\n  network: network.yaml\n"));
    assertEquals(2, intermodal.getNetwork().getRange().getMin());
    assertEquals("own", intermodal.getNetwork().getName());
    assertEquals(new TestRange(1, 5), intermodal.getTransport().getRange());
  }

  /** A key of a section, given at the top level of settings filling another section, is a problem naming it */
  @Test
  public void testSectionKeyAtTheTopLevelOfSettingsFillingASectionIsAProblem() {
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_KEY,
        () -> createFromText(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class, "name: x\n"));
    assertEquals("name", problem.getSubject());
  }

  /**
   * A key of nested settings, given in the source naming the files of the nested settings, is no key of the settings
   * holding them
   */
  @Test
  public void testKeyOfNestedSettingsInTheNamingSourceIsAProblem() {
    SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_KEY,
        () -> createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderSettings.class,
            SettingsSource.ofText(FLAT_TEST_SCHEMA, "outputDirectory: out\n")));
  }
}
