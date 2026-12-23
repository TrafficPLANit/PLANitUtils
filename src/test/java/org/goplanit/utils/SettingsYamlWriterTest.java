package org.goplanit.utils;

import org.goplanit.utils.containers.RawValueUtils;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.geo.PlanitCrsUtils;
import org.goplanit.utils.geo.PlanitJtsUtils;
import org.goplanit.utils.settings.*;
import org.goplanit.utils.settings.SettingsFileContentType;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.settings.annotations.SettingsHeader;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsRead;
import org.goplanit.utils.settings.annotations.SettingsTopLevelValue;
import org.goplanit.utils.settings.annotations.SettingsWrite;
import org.goplanit.utils.unit.DurationWithUnit;
import org.goplanit.utils.unit.Unit;
import org.goplanit.utils.yaml.SimpleYamlReader;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of {@link SettingsYamlWriter}: settings written out as YAML text, every key or only those differing from fresh
 * settings, with descriptions or without, and read back by {@link SettingsYamlLoader} into equal settings, one test
 * per scenario of the settings-config-files spec, on the settings classes of {@link SettingsTestFixtures}
 *
 * @author markr
 */
public class SettingsYamlWriterTest extends SettingsTestFixtures {

  /**
   * Settings filling no section themselves, holding the test settings and passing the country they are made with on
   * to them, with no getter of the country of their own
   */
  public static final class TestCountryHolderSettings {

    /** settings of the section test */
    private final TestSettings test;

    /** Constructor without a country */
    public TestCountryHolderSettings() {
      this.test = new TestSettings();
    }

    /** @param country made with, a value at the top level, passed on to the test settings */
    public TestCountryHolderSettings(
        @SettingsTopLevelValue(key = "country", description = "The country the settings are made for") String country) {
      this.test = new TestSettings(country);
    }

    /** @return the settings of the section test */
    public TestSettings getTest() {
      return test;
    }
  }

  /** Settings filling no section, whose one key's default depends on the country they are made for */
  @SettingsHeader(key = "planitCountryDefaultTestSettings", version = 1)
  public static final class TestCountryDefaultSettings {

    /** the country made with, null when made without */
    private final String country;

    /** the side of the road traffic keeps to, by default that of the country */
    private String drivingSide;

    /** Constructor without a country */
    public TestCountryDefaultSettings() {
      this(null);
    }

    /** @param country made with, a value at the top level */
    public TestCountryDefaultSettings(
        @SettingsTopLevelValue(key = "country", description = "The country the settings are made for") String country) {
      this.country = country;
      this.drivingSide = "Australia".equals(country) ? "left" : "right";
    }

    /** @return the country made with, null when made without */
    @SettingsRead(key = "country")
    public String getCountry() {
      return country;
    }

    /** @return the side of the road traffic keeps to */
    @SettingsRead(key = "drivingSide")
    public String getDrivingSide() {
      return drivingSide;
    }

    /** @param drivingSide the side of the road traffic keeps to */
    @SettingsWrite(key = "drivingSide", level = SettingsKeyLevel.STANDARD,
        description = "The side of the road traffic keeps to")
    public void setDrivingSide(String drivingSide) {
      this.drivingSide = drivingSide;
    }
  }

  /** The comment above the header line of settings written out with descriptions */
  private static final String HEADER_COMMENT = "# The kind of these settings and the version of their keys\n";

  /** The file a writer is made for when only its text is checked, never written */
  private static final Path UNWRITTEN_FILE = Path.of("settings.yaml");

  /** The schema of the settings whose default depends on their country */
  private static final SettingsSchema COUNTRY_DEFAULT_TEST_SCHEMA =
      new SettingsSchema(TestCountryDefaultSettings.class);

  /**
   * Change a key of each kind of the test settings from its default, the paths and the number excepted, so the text
   * written is the same in every run
   *
   * @param settings to change
   * @return the settings changed
   */
  private static TestSettings change(TestSettings settings) {
    settings.setName("Sydney");
    settings.activateType("tertiary");
    settings.excludeId(9);
    settings.excludeId(7);
    settings.addGroup(1, 2);
    settings.overrideKind(123, UserOverride.of(TestKind.RAMP_METER));
    settings.overrideKind(456, UserOverride.of(TestKind.SIGNAL, "checked on site"));
    settings.overrideLanes(12, UserOverride.of(new TestLanes(2, 1), "imagery"));
    settings.getNested().setSteps(5);
    return settings;
  }

  /**
   * Settings read back from text written out, which starts with its header
   *
   * @param <T> type of the settings
   * @param schema of the text
   * @param settingsClass to make
   * @param text written out
   * @return the settings
   */
  private static <T> T readBack(SettingsSchema schema, Class<T> settingsClass, String text) {
    return createFromSources(schema, settingsClass, SettingsSource.ofText(text));
  }

  /**
   * The text of settings written out, by a writer made for a file it does not write
   *
   * @param schema the layout of the text
   * @param settings to write out
   * @param content which keys to write
   * @param withDescriptions true to write the descriptions as comments
   * @return the text
   */
  private static String textOf(SettingsSchema schema, Object settings, SettingsFileContentType content,
      boolean withDescriptions) {
    return new SettingsYamlWriter(schema, settings, content, withDescriptions, false, UNWRITTEN_FILE).toString();
  }

  /**
   * The text of settings written out with descriptions and the defaults in them, by a writer made for a file it does
   * not write
   *
   * @param schema the layout of the text
   * @param settings to write out
   * @param content which keys to write
   * @return the text
   */
  private static String textWithDefaultsOf(SettingsSchema schema, Object settings, SettingsFileContentType content) {
    return new SettingsYamlWriter(schema, settings, content, true, true, UNWRITTEN_FILE).toString();
  }

  /**
   * The line just above a line of text, such as the last comment line above a key
   *
   * @param text written out
   * @param line of the text, whole
   * @return the line above it
   */
  private static String lineAbove(String text, String line) {
    var lines = List.of(text.split("\n"));
    var index = lines.indexOf(line);
    assertTrue(index > 0, () -> "No line above '" + line + "' in\n" + text);
    return lines.get(index - 1);
  }

  /**
   * With descriptions, each section starts with its description and each key has its description above it, with what
   * it does when it is not a plain replace and the values of an enum it takes; keys and sections go by level, under a
   * heading per level, and by name within a level; a key with no value is commented out at its depth; a key with former
   * names gives them; and the {@code +} and {@code -} forms of a list are left out, as the whole list is written
   */
  @Test
  public void testAllKeysWithDescriptions() {
    var text = textOf(TEST_SCHEMA, change(new TestSettings()), SettingsFileContentType.ALL_KEYS, true);
    assertEquals(HEADER_COMMENT
        + "planitTestSettings: 1\n"
        + "# The country the settings are made for\n"
        + "# country:\n"
        + "test:\n"
        + "  # Settings with a key of each kind the loader handles\n"
        + "  # --- standard ---\n"
        + "  # A path\n"
        + "  # inputFile:\n"
        + "  # A location\n"
        + "  # inputSource:\n"
        + "  # A text\n"
        + "  name: Sydney\n"
        + "  # A folder\n"
        + "  # outputFolder:\n"
        + "  # Types, replacing the defaults\n"
        + "  types: [primary, secondary, tertiary]\n"
        + "  # --- common ---\n"
        + "  # A yes or no choice\n"
        + "  enabled: false\n"
        + "  # An enum value\n"
        + "  # Values: SIGNAL, RAMP_METER\n"
        + "  kind: SIGNAL\n"
        + "  # --- uncommon ---\n"
        + "  # Ids left out (adds to the list)\n"
        + "  excludedIds: [7, 9]\n"
        + "  # Groups of ids, one group per entry (adds to the list)\n"
        + "  groups:\n"
        + "    - [1, 2]\n"
        + "  # Kinds by id, in place of what the input says (adds or replaces by key)\n"
        + "  # Values: SIGNAL, RAMP_METER\n"
        + "  kindOverrides:\n"
        + "    123: RAMP_METER\n"
        + "    456: {value: SIGNAL, reason: checked on site}\n"
        + "  # Lanes by id, in place of what the input says (adds or replaces by key)\n"
        + "  lanesOverrides:\n"
        + "    12: {value: {backward: 1, forward: 2}, reason: imagery}\n"
        + "  # A distance in metres\n"
        + "  # Former names: maximumReachInMeters\n"
        + "  maximumReachMeters: 40.0\n"
        + "  # A whole or decimal number\n"
        + "  # threshold:\n"
        + "  # --- rare ---\n"
        + "  nested:\n"
        + "    # Settings nested in the test settings\n"
        + "    # --- rare ---\n"
        + "    # Search steps\n"
        + "    steps: 5\n"
        + "  # A whole number\n"
        + "  seed: 42\n", text);
  }

  /** Without descriptions, the keys with a value come in the same order, with no comment at all */
  @Test
  public void testAllKeysWithoutDescriptions() {
    var text = textOf(TEST_SCHEMA, change(new TestSettings()), SettingsFileContentType.ALL_KEYS, false);
    assertEquals("planitTestSettings: 1\n"
        + "test:\n"
        + "  name: Sydney\n"
        + "  types: [primary, secondary, tertiary]\n"
        + "  enabled: false\n"
        + "  kind: SIGNAL\n"
        + "  excludedIds: [7, 9]\n"
        + "  groups:\n"
        + "    - [1, 2]\n"
        + "  kindOverrides:\n"
        + "    123: RAMP_METER\n"
        + "    456: {value: SIGNAL, reason: checked on site}\n"
        + "  lanesOverrides:\n"
        + "    12: {value: {backward: 1, forward: 2}, reason: imagery}\n"
        + "  maximumReachMeters: 40.0\n"
        + "  nested:\n"
        + "    steps: 5\n"
        + "  seed: 42\n", text);
  }

  /**
   * Settings with one key changed from its default give that key and nothing else besides the header; with
   * descriptions, only the heading of its level; unchanged settings give the header alone
   */
  @Test
  public void testOnlyTheChoicesMade() {
    var settings = new TestSettings();
    settings.setName("Sydney");
    assertEquals("planitTestSettings: 1\ntest:\n  name: Sydney\n",
        textOf(TEST_SCHEMA, settings, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, false));
    assertEquals(HEADER_COMMENT
            + "planitTestSettings: 1\n"
            + "test:\n"
            + "  # Settings with a key of each kind the loader handles\n"
            + "  # --- standard ---\n"
            + "  # A text\n"
            + "  name: Sydney\n",
        textOf(TEST_SCHEMA, settings, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, true));
    assertEquals(HEADER_COMMENT + "planitTestSettings: 1\n",
        textOf(TEST_SCHEMA, new TestSettings(), SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, true));
  }

  /**
   * The values the constructor took follow the header, and the fresh settings compared with are made with them, so a
   * key whose default depends on them is compared with the right default
   */
  @Test
  public void testTopLevelValues() {
    var settings = new TestSettings("Australia");
    settings.setEnabled(true);
    assertEquals("planitTestSettings: 1\ncountry: Australia\ntest:\n  enabled: true\n",
        textOf(TEST_SCHEMA, settings, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, false));
  }

  /**
   * Settings holding the settings of the sections, which they pass the values they are made with on to, have their
   * values at the top level read from the settings of the first section, like their keys at the top level
   */
  @Test
  public void testTopLevelValuesOfSettingsHoldingTheSections() {
    var settings = new TestCountryHolderSettings("Australia");
    settings.getTest().setEnabled(true);
    var text = textOf(TEST_SCHEMA, settings, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, false);
    assertEquals("planitTestSettings: 1\ncountry: Australia\ntest:\n  enabled: true\n", text);
    assertEquals("Australia", readBack(TEST_SCHEMA, TestCountryHolderSettings.class, text).getTest().getCountry());
  }

  /**
   * Settings changed in code, written out with every key, with and without descriptions, or with only the keys that
   * differ, and read back into fresh settings, give the values written out
   */
  @Test
  public void testRoundTrip() throws IOException {
    var settings = change(new TestSettings("Australia"));
    settings.setInputFile(tempDir.resolve("data/x.pbf"));
    settings.setOutputFolder(tempDir.resolve("out").toFile());
    settings.setInputSource(new URL("https://example.org/x"));
    settings.setThreshold(7.5);
    var allKeys = textOf(TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false);
    for (var content : SettingsFileContentType.values()) {
      for (var withDescriptions : List.of(true, false)) {
        var text = textOf(TEST_SCHEMA, settings, content, withDescriptions);
        var readBack = readBack(TEST_SCHEMA, TestSettings.class, text);
        assertEquals(allKeys, textOf(TEST_SCHEMA, readBack, SettingsFileContentType.ALL_KEYS, false));
        assertEquals("Australia", readBack.getCountry());
        assertEquals(settings.getInputFile(), readBack.getInputFile());
        assertEquals(settings.getOutputFolder(), readBack.getOutputFolder());
        assertEquals(settings.getInputSource(), readBack.getInputSource());
        assertEquals(7.5, readBack.getThreshold());
        assertEquals(List.of("primary", "secondary", "tertiary"), readBack.getTypes());
        assertEquals(Set.of(7L, 9L), readBack.getExcludedIds());
        assertArrayEquals(new long[] {1, 2}, readBack.getGroups().get(0));
        assertEquals(settings.getKindOverrides(), readBack.getKindOverrides());
        assertEquals(settings.getLanesOverrides(), readBack.getLanesOverrides());
        assertEquals(5, readBack.getNested().getSteps());
      }
    }
  }

  /**
   * A key at the top level is written once, after the header, through the converter of its type, and read back into the
   * settings of every section; a section with no key of its own is left out
   */
  @Test
  public void testTopLevelKeysAndConverters() {
    var settings = new TestTopLevelHolderSettings();
    settings.getNetwork().setRange(new TestRange(1, 5));
    settings.getTransport().setRange(new TestRange(1, 5));
    settings.getNetwork().setName("north");
    var text = textOf(TOP_LEVEL_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false);
    var lines = text.lines().collect(Collectors.toList());
    assertEquals(4, lines.size());
    assertEquals(List.of("planitTopLevelTestSettings: 1", "network:", "  name: north"),
        List.of(lines.get(0), lines.get(2), lines.get(3)));
    assertTrue(lines.get(1).startsWith("range: {"));

    var readBack = readBack(TOP_LEVEL_TEST_SCHEMA, TestTopLevelHolderSettings.class, text);
    assertEquals(new TestRange(1, 5), readBack.getNetwork().getRange());
    assertEquals(new TestRange(1, 5), readBack.getTransport().getRange());
    assertEquals("north", readBack.getNetwork().getName());
  }

  /** Settings with a key that has no getter of its whole value cannot be written out, a mistake in the code */
  @Test
  public void testKeyWithoutReadRefused() {
    assertThrows(PlanItRunTimeException.class,
        () -> textOf(ORDER_TEST_SCHEMA, new TestOrderHolderSettings(), SettingsFileContentType.ALL_KEYS, false));
  }

  /** A file holds the text, read back by the loader */
  @Test
  public void testFileWritten() throws IOException {
    var file = tempDir.resolve("settings.yaml");
    new SettingsYamlWriter(TEST_SCHEMA, change(new TestSettings()),
        SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, true, false, file)
        .write();
    var readBack = createFromSources(TEST_SCHEMA, TestSettings.class, SettingsSource.ofFile(file));
    assertEquals("Sydney", readBack.getName());
    assertEquals(Map.of(12L, UserOverride.of(new TestLanes(2, 1), "imagery")), readBack.getLanesOverrides());
  }

  /** A coordinate reference system is written as its code and a decimal format as its pattern, both read back equal */
  @Test
  public void testCoordinateReferenceSystemAndDecimalFormatWrittenBack() {
    var settings = new TestValueTypeSettings();
    settings.setDestinationCrs(PlanitCrsUtils.createCoordinateReferenceSystem("EPSG:28356"));
    settings.setDecimalFormat(new DecimalFormat("#.###"));
    var text = textOf(VALUE_TYPE_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false);
    var written = RawValueUtils.asMap(SimpleYamlReader.read(text));
    assertEquals("EPSG:28356", written.get("destinationCrs"));
    assertEquals(new DecimalFormat("#.###").toPattern(), written.get("decimalFormat"));

    var readBack = readBack(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class, text);
    assertEquals(settings.getDestinationCrs(), readBack.getDestinationCrs());
    assertEquals(settings.getDecimalFormat(), readBack.getDecimalFormat());
  }

  /** A tab in a one-character key is written as {@code "\t"} and read back equal */
  @Test
  public void testTabWrittenBack() {
    var settings = new TestValueTypeSettings();
    settings.setSeparator('\t');
    var text = textOf(VALUE_TYPE_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false);
    assertTrue(text.contains("separator: \"\\t\"\n"), text);
    assertEquals('\t', readBack(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class, text).getSeparator());
  }

  /**
   * A value at the top level a constructor took as an enum is written as its constant, and the settings read back are
   * made with it
   */
  @Test
  public void testTopLevelValueOfAnEnumWrittenBack() {
    var settings = new TestValueTypeSettings(TestKind.RAMP_METER);
    settings.setTimePeriodDuration(DurationWithUnit.of(30, Unit.MINUTE));
    var text = textOf(VALUE_TYPE_TEST_SCHEMA, settings, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, false);
    assertEquals(
        "planitValueTypeTestSettings: 1\nkind: RAMP_METER\ntimePeriodDuration: {value: 30.0, unit: MINUTE}\n", text);
    assertEquals(TestKind.RAMP_METER,
        readBack(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class, text).getKind());
  }

  /** A polygon is written as WKT, a coordinate by its latitude and longitude, and both read back equal */
  @Test
  public void testPolygonAndCoordinatesWrittenBack() {
    var settings = new TestValueTypeSettings();
    settings.setBoundingArea(PlanitJtsUtils.create2DPolygon(new Envelope(151.1, 151.3, -33.95, -33.8)));
    settings.setLocation(new Coordinate(151.21, -33.86));
    settings.overrideLocation("a1", UserOverride.of(new Coordinate(151.2, -33.87), "moved off the road"));
    var text = textOf(VALUE_TYPE_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false);
    assertTrue(text.contains("boundingArea: {polygon: "), text);

    var readBack = readBack(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class, text);
    assertTrue(settings.getBoundingArea().equalsTopo(readBack.getBoundingArea()), text);
    assertEquals(settings.getLocation(), readBack.getLocation());
    assertEquals(settings.getLocationOverrides(), readBack.getLocationOverrides());
  }

  /** Clock times are written with their seconds, as keys and as values, and read back equal */
  @Test
  public void testClockTimesWrittenBack() {
    var settings = new TestValueTypeSettings();
    settings.addPeriod(LocalTime.of(6, 0), LocalTime.of(9, 59, 59));
    var text = textOf(VALUE_TYPE_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false);
    assertTrue(text.contains("06:00:00") && text.contains("09:59:59"), text);
    assertEquals(settings.getPeriods(),
        readBack(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class, text).getPeriods());
  }

  /** A duration is written as its value and unit on one line, as given, and read back equal */
  @Test
  public void testDurationWrittenBackAsGiven() {
    var settings = new TestValueTypeSettings();
    settings.setTimePeriodDuration(DurationWithUnit.of(30, Unit.MINUTE));
    var text = textOf(VALUE_TYPE_TEST_SCHEMA, settings, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, false);
    assertEquals("planitValueTypeTestSettings: 1\ntimePeriodDuration: {value: 30.0, unit: MINUTE}\n", text);
    assertEquals(settings.getTimePeriodDuration(),
        readBack(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class, text).getTimePeriodDuration());
  }

  /**
   * Settings filling no section have every key of their class at the top level, inherited ones included, by level,
   * then the keys of a class before those of the classes extending it, then by name, under the header comment when
   * written with descriptions, and read back into equal settings. The folder key of the base class comes first, though
   * the class of the nested settings repeats its annotation on an override
   */
  @Test
  public void testSettingsFillingNoSection() {
    var settings = new TestFlatNestedSettings();
    settings.setOutputDirectory("out");
    var text = textOf(FLAT_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, true);
    assertEquals(HEADER_COMMENT
        + "planitFlatTestSettings: 1\n"
        + "# --- standard ---\n"
        + "# A folder, as text\n"
        + "outputDirectory: out\n"
        + "# A file name\n"
        + "fileName: default.xml\n"
        + "# --- uncommon ---\n"
        + "# A yes or no choice\n"
        + "removeDangling: true\n", text);
    assertEquals("out", readBack(FLAT_TEST_SCHEMA, TestFlatNestedSettings.class, text).getOutputDirectory());
  }

  /**
   * Settings holding nested settings, written to a file, name a file for each of their nested settings there, each
   * written to a file of its own next to it, named after the file naming it followed by the key, and the files read
   * back give the same settings
   */
  @Test
  public void testNestedSettingsWrittenToFilesNamedAfterTheFileNamingThem() throws IOException {
    var settings = new TestFlatHolderSettings();
    settings.getNetwork().setOutputDirectory("out");
    settings.getNetwork().setRemoveDangling(false);
    var file = tempDir.resolve("run/holder.yaml");
    new SettingsYamlWriter(FLAT_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false, false, file).write();
    assertEquals("planitFlatTestSettings: 1\nnetwork: holder_network.yaml\nzoning: holder_zoning.yaml\n",
        Files.readString(file));
    assertEquals("planitFlatTestSettings: 1\noutputDirectory: out\nfileName: default.xml\nremoveDangling: false\n",
        Files.readString(file.resolveSibling("holder_network.yaml")));

    var readBack = createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderSettings.class, SettingsSource.ofFile(file));
    assertEquals("out", readBack.getNetwork().getOutputDirectory());
    assertFalse(readBack.getNetwork().isRemoveDangling());
    assertEquals(new TestFlatSettings().getFileName(), readBack.getZoning().getFileName());
  }

  /**
   * Two settings holding nested settings, written to two files in one folder, each keep the files of their own nested
   * settings, so neither writes over the other's, and each read back gives its own settings
   */
  @Test
  public void testTwoSettingsWrittenIntoOneFolderKeepTheirNestedSettingsFiles() throws IOException {
    var first = new TestFlatHolderSettings();
    first.getNetwork().setOutputDirectory("first");
    var second = new TestFlatHolderSettings();
    second.getNetwork().setOutputDirectory("second");
    var firstFile = tempDir.resolve("first.yaml");
    var secondFile = tempDir.resolve("second.yaml");
    new SettingsYamlWriter(FLAT_TEST_SCHEMA, first, SettingsFileContentType.ALL_KEYS, false, false, firstFile).write();
    new SettingsYamlWriter(FLAT_TEST_SCHEMA, second, SettingsFileContentType.ALL_KEYS, false, false, secondFile)
        .write();

    for (var fileAndFolder : Map.of(firstFile, "first", secondFile, "second").entrySet()) {
      var readBack = createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderSettings.class,
          SettingsSource.ofFile(fileAndFolder.getKey()));
      assertEquals(fileAndFolder.getValue(), readBack.getNetwork().getOutputDirectory());
    }
  }

  /**
   * Nested settings giving a schema of another header are written to a file starting with that header, their values
   * written by that schema's converters, and the files read back give the same settings
   */
  @Test
  public void testNestedSettingsOfAnotherHeaderWrittenUnderTheirHeader() throws IOException {
    var settings = new TestFlatHolderOfValueTypeSettings();
    settings.getValueTypes().setTimePeriodDuration(DurationWithUnit.of(30, Unit.MINUTE));
    var file = tempDir.resolve("run/holder.yaml");
    new SettingsYamlWriter(
        FLAT_TEST_SCHEMA, settings, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, false, false, file).write();
    assertEquals("planitValueTypeTestSettings: 1\ntimePeriodDuration: {value: 30.0, unit: MINUTE}\n",
        Files.readString(file.resolveSibling("holder_valueTypes.yaml")));

    var readBack =
        createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderOfValueTypeSettings.class, SettingsSource.ofFile(file));
    assertEquals(DurationWithUnit.of(30, Unit.MINUTE), readBack.getValueTypes().getTimePeriodDuration());
  }

  /**
   * Settings filling a section, whose nested settings differ in a key at the top level, written to a file, name the
   * files of their nested settings inside that section, each file written next to it holding its own top level and
   * section, and the files read back give the same settings
   */
  @Test
  public void testFilesNamedInsideASectionWrittenThere() throws IOException {
    var settings = new TestTopLevelIntermodalSettings();
    settings.getNetwork().setName("own");
    settings.getNetwork().setRange(new TestRange(1, 5));
    var file = tempDir.resolve("run/intermodal.yaml");
    new SettingsYamlWriter(TOP_LEVEL_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false, false, file)
        .write();
    assertEquals("planitTopLevelTestSettings: 1\nintermodal:\n  network: intermodal_network.yaml\n"
        + "  transport: intermodal_transport.yaml\n", Files.readString(file));
    assertTrue(Files.exists(file.resolveSibling("intermodal_network.yaml")));

    var readBack =
        createFromSources(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class, SettingsSource.ofFile(file));
    assertEquals("own", readBack.getNetwork().getName());
    assertEquals(new TestRange(1, 5), readBack.getNetwork().getRange());
    assertNull(readBack.getTransport().getRange());
  }

  /**
   * Settings filling a section, whose nested settings agree on every key at the top level, are written as one file:
   * those keys at its top level, then the keys of each nested settings' section inline inside its own section, nested
   * settings with no key to write left out, and the file read back gives the same settings
   */
  @Test
  public void testNestedSettingsAgreeingWrittenAsOneFile() throws IOException {
    var settings = new TestTopLevelIntermodalSettings();
    settings.getNetwork().setName("own");
    settings.getNetwork().setRange(new TestRange(1, 5));
    settings.getTransport().setRange(new TestRange(1, 5));
    var file = tempDir.resolve("run/intermodal.yaml");
    new SettingsYamlWriter(TOP_LEVEL_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false, false, file)
        .write();
    var lines = Files.readAllLines(file);
    assertEquals(5, lines.size());
    assertEquals(List.of("planitTopLevelTestSettings: 1", "intermodal:", "  network:", "    name: own"),
        List.of(lines.get(0), lines.get(2), lines.get(3), lines.get(4)));
    assertTrue(lines.get(1).startsWith("range: {"));
    assertFalse(Files.exists(file.resolveSibling("intermodal_network.yaml")));

    var readBack =
        createFromSources(TOP_LEVEL_TEST_SCHEMA, TestTopLevelIntermodalSettings.class, SettingsSource.ofFile(file));
    assertEquals("own", readBack.getNetwork().getName());
    assertEquals(new TestRange(1, 5), readBack.getNetwork().getRange());
    assertEquals(new TestRange(1, 5), readBack.getTransport().getRange());
  }

  /**
   * Settings holding nested settings, written as one file, give each nested settings' keys under its key, as their own
   * file would hold them without the header, name no other file, and the file read back gives the same settings
   */
  @Test
  public void testNestedSettingsWrittenAsOneFile() throws IOException {
    var settings = new TestFlatHolderSettings();
    settings.getNetwork().setOutputDirectory("out");
    settings.getNetwork().setRemoveDangling(false);
    var file = tempDir.resolve("run/holder.yaml");
    new SettingsYamlWriter(FLAT_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false, false, file, true)
        .write();
    assertEquals("planitFlatTestSettings: 1\nnetwork:\n  outputDirectory: out\n  fileName: default.xml\n"
        + "  removeDangling: false\nzoning:\n  outputDirectory: default\n  fileName: default.xml\n",
        Files.readString(file));
    assertFalse(Files.exists(file.resolveSibling("holder_network.yaml")));

    var readBack = createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderSettings.class, SettingsSource.ofFile(file));
    assertEquals("out", readBack.getNetwork().getOutputDirectory());
    assertFalse(readBack.getNetwork().isRemoveDangling());
    assertEquals(new TestFlatSettings().getFileName(), readBack.getZoning().getFileName());
  }

  /**
   * Written as one file with descriptions, each key giving nested settings starts with its description, followed by
   * the headings and descriptions of the keys of the nested settings, and the file read back gives the same settings
   */
  @Test
  public void testNestedSettingsWrittenAsOneFileWithDescriptions() throws IOException {
    var settings = new TestFlatHolderSettings();
    var file = tempDir.resolve("holder.yaml");
    new SettingsYamlWriter(FLAT_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, true, false, file, true)
        .write();
    var text = Files.readString(file);
    assertTrue(text.contains("network:\n  # The settings file of the nested network settings\n  # --- standard ---\n"),
        text);
    assertFalse(text.contains("holder_"), text);
    var readBack = createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderSettings.class, SettingsSource.ofFile(file));
    assertEquals(settings.getNetwork().getFileName(), readBack.getNetwork().getFileName());
  }

  /**
   * Nested settings giving a schema of another header, written as one file, give their keys under their key, written
   * by that schema's converters, and the file read back gives the same settings
   */
  @Test
  public void testNestedSettingsOfAnotherHeaderWrittenAsOneFile() throws IOException {
    var settings = new TestFlatHolderOfValueTypeSettings();
    settings.getValueTypes().setTimePeriodDuration(DurationWithUnit.of(30, Unit.MINUTE));
    var file = tempDir.resolve("run/holder.yaml");
    new SettingsYamlWriter(FLAT_TEST_SCHEMA, settings, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, false,
        false, file, true).write();
    assertEquals("planitFlatTestSettings: 1\nvalueTypes:\n  timePeriodDuration: {value: 30.0, unit: MINUTE}\n",
        Files.readString(file));
    assertFalse(Files.exists(file.resolveSibling("holder_valueTypes.yaml")));

    var readBack =
        createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderOfValueTypeSettings.class, SettingsSource.ofFile(file));
    assertEquals(DurationWithUnit.of(30, Unit.MINUTE), readBack.getValueTypes().getTimePeriodDuration());
  }

  /**
   * Nested settings giving a schema of another header that fill a section of it, written as one file, give under their
   * key the keys of a file of their own below its header, its top level and its section, and the file read back gives
   * the same settings
   */
  @Test
  public void testNestedSettingsOfAnotherHeaderFillingASectionWrittenAsOneFile() throws IOException {
    var settings = new TestFlatHolderOfSectionSettings();
    settings.getNetwork().setRange(new TestRange(1, 5));
    settings.getNetwork().setName("inline");
    var file = tempDir.resolve("run/holder.yaml");
    new SettingsYamlWriter(FLAT_TEST_SCHEMA, settings, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, false,
        false, file, true).write();
    assertEquals("planitFlatTestSettings: 1\nnetwork:\n  range: {min: 1, max: 5}\n  network:\n    name: inline\n",
        Files.readString(file));
    assertFalse(Files.exists(file.resolveSibling("holder_network.yaml")));

    var readBack =
        createFromSources(FLAT_TEST_SCHEMA, TestFlatHolderOfSectionSettings.class, SettingsSource.ofFile(file));
    assertEquals(new TestRange(1, 5), readBack.getNetwork().getRange());
    assertEquals("inline", readBack.getNetwork().getName());
  }

  /**
   * Nested settings filling a section that differ at the top level cannot be written as one file, as they take the
   * keys at its top level: the writer refuses rather than lose a value; agreeing, they are written as one file
   */
  @Test
  public void testNestedSettingsDifferingAtTheTopLevelRefusedAsOneFile() {
    var settings = new TestTopLevelIntermodalSettings();
    settings.getNetwork().setRange(new TestRange(1, 5));
    var file = tempDir.resolve("intermodal.yaml");
    assertThrows(IllegalStateException.class, () -> new SettingsYamlWriter(TOP_LEVEL_TEST_SCHEMA, settings,
        SettingsFileContentType.ALL_KEYS, false, false, file, true));

    settings.getTransport().setRange(new TestRange(1, 5));
    var text = new SettingsYamlWriter(TOP_LEVEL_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false, false,
        file, true).toString();
    assertFalse(text.contains("intermodal_"), text);
  }

  /**
   * With descriptions and defaults, a key replacing one value whose value differs from its default has the default as
   * the last line of its description, after the values of its enum, in a file of every key and in one of the keys
   * differing from defaults; a key at its default has none
   */
  @Test
  public void testDefaultInDescriptionOfAChangedValue() {
    var settings = new TestSettings();
    settings.setKind(TestKind.RAMP_METER);
    for (var content : SettingsFileContentType.values()) {
      var text = textWithDefaultsOf(TEST_SCHEMA, settings, content);
      assertTrue(text.contains(
          "  # An enum value\n  # Values: SIGNAL, RAMP_METER\n  # Default: SIGNAL\n  kind: RAMP_METER\n"), text);
    }
    assertEquals("  # A whole number",
        lineAbove(textWithDefaultsOf(TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS), "  seed: 42"));
  }

  /** A small section's default is written on one line, as its value is */
  @Test
  public void testDefaultInDescriptionOfASmallSection() {
    var settings = new TestValueTypeSettings();
    settings.setTimePeriodDuration(DurationWithUnit.of(30, Unit.MINUTE));
    var text = textWithDefaultsOf(VALUE_TYPE_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS);
    assertEquals("# Default: {value: 1.0, unit: HOUR}",
        lineAbove(text, "timePeriodDuration: {value: 30.0, unit: MINUTE}"));
  }

  /** A key taking a list gets no default, however it changed */
  @Test
  public void testNoDefaultInDescriptionOfAList() {
    var settings = new TestSettings();
    settings.activateType("tertiary");
    var text = textWithDefaultsOf(TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS);
    assertFalse(lineAbove(text, "  types: [primary, secondary, tertiary]").contains("Default:"), text);
  }

  /** A key with no value, written commented out, gets the default it has */
  @Test
  public void testDefaultInDescriptionOfAKeyWithNoValue() {
    var settings = new TestSettings();
    settings.setName(null);
    var text = textWithDefaultsOf(TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS);
    assertEquals("  # Default: default", lineAbove(text, "  # name:"));
  }

  /** The default is that of fresh settings made with the same values at the top level, here the country */
  @Test
  public void testDefaultInDescriptionMadeWithTheTopLevelValues() {
    var settings = new TestCountryDefaultSettings("Australia");
    settings.setDrivingSide("right");
    var text = textWithDefaultsOf(COUNTRY_DEFAULT_TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS);
    assertEquals("# Default: left", lineAbove(text, "drivingSide: right"));
  }

  /**
   * Without descriptions the defaults write nothing, the file being the one written without them; with descriptions but
   * not the defaults, no default is written
   */
  @Test
  public void testDefaultsWrittenOnlyWithDescriptionsAndTheirOption() {
    var settings = new TestSettings();
    settings.setKind(TestKind.RAMP_METER);
    assertEquals(textOf(TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false),
        new SettingsYamlWriter(TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false, true, UNWRITTEN_FILE)
            .toString());
    assertFalse(textOf(TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, true).contains("Default:"));
  }

  /** A file written with the defaults in its descriptions reads back into the same settings */
  @Test
  public void testFileWithDefaultsReadBack() {
    var settings = change(new TestSettings());
    settings.setKind(TestKind.RAMP_METER);
    var readBack = readBack(TEST_SCHEMA, TestSettings.class,
        textWithDefaultsOf(TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS));
    assertEquals(textOf(TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, true),
        textOf(TEST_SCHEMA, readBack, SettingsFileContentType.ALL_KEYS, true));
  }
}
