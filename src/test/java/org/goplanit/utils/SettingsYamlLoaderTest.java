package org.goplanit.utils;

import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.geo.PlanitCrsUtils;
import org.goplanit.utils.geo.PlanitJtsUtils;
import org.goplanit.utils.settings.SettingsFileContentType;
import org.goplanit.utils.settings.SettingsSchema;
import org.goplanit.utils.problem.Problem;
import org.goplanit.utils.settings.problem.SettingsProblemKind;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.settings.SettingsYamlWriter;
import org.goplanit.utils.settings.UserOverride;
import org.goplanit.utils.test.SettingsYamlAssertionUtils;
import org.goplanit.utils.unit.DurationWithUnit;
import org.goplanit.utils.unit.Unit;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;

import java.io.IOException;
import java.text.DecimalFormat;
import java.nio.file.Path;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of {@link SettingsYamlLoader}: YAML files and text filling settings through their annotated methods, one test
 * per scenario of the settings-config-files spec, on the settings classes of {@link SettingsTestFixtures}. Nested
 * settings, made from the files their keys name or from keys given inline, are tested in
 * {@link SettingsYamlLoaderNestedSettingsTest}
 *
 * @author markr
 */
public class SettingsYamlLoaderTest extends SettingsTestFixtures {

  /**
   * A source of YAML text under the test header
   *
   * @param body the lines after the header
   * @return the source
   */
  private static SettingsSource text(String body) {
    return SettingsSource.ofText(TEST_SCHEMA, body);
  }

  /**
   * Test settings made from the sources, the section {@code test}
   *
   * @param sources in order
   * @return the settings
   */
  private static TestSettings load(SettingsSource... sources) {
    return createFromSources(TEST_SCHEMA, TestSettings.class, sources);
  }

  /**
   * The problems making settings from sources of a schema stops with
   *
   * @param schema of the sources
   * @param settingsClass to make
   * @param sources in order
   * @return the problems
   */
  private static List<Problem<SettingsProblemKind>> problemsOf(
      SettingsSchema schema,
      Class<?> settingsClass,
      SettingsSource... sources) {
    return SettingsYamlAssertionUtils.assertThrowsSettingsProblems(
        () -> createFromSources(schema, settingsClass, sources));
  }

  /**
   * The problems making test settings from the sources stops with
   *
   * @param sources in order
   * @return the problems
   */
  private static List<Problem<SettingsProblemKind>> problemsOf(SettingsSource... sources) {
    return problemsOf(TEST_SCHEMA, TestSettings.class, sources);
  }

  /**
   * Settings holding both sections of the top level test sources, made from a text under their header
   *
   * @param body the lines after the header
   * @return the settings
   */
  private static TestTopLevelHolderSettings loadTopLevel(String body) {
    return createFromText(TOP_LEVEL_TEST_SCHEMA, TestTopLevelHolderSettings.class, body);
  }

  /**
   * The keys a text under the header of the order test sources applies, in the order it applies them
   *
   * @param body the lines after the header
   * @return the keys applied, in the order applied
   */
  private static List<String> appliedOrderOf(String body) {
    return createFromText(ORDER_TEST_SCHEMA, TestOrderHolderSettings.class, body).getCalls();
  }

  /**
   * Count the problems of one kind
   *
   * @param problems to count in
   * @param kind to count
   * @return the count
   */
  private static long count(List<Problem<SettingsProblemKind>> problems, SettingsProblemKind kind) {
    return problems.stream().filter(problem -> problem.getKind() == kind).count();
  }

  /** A key left out of every source keeps the default of the settings */
  @Test
  public void testKeyLeftOutKeepsDefault() {
    var settings = load(text("test:\n  name: x\n"));
    assertEquals(TestSettings.DEFAULT_MAXIMUM_REACH_METERS, settings.getMaximumReachMeters());
    assertEquals("x", settings.getName());
  }

  /** Code that changes the settings after the files replaces what the files gave */
  @Test
  public void testChangedInCodeAfterTheFiles() {
    var settings = load(text("test:\n  maximumReachMeters: 50\n"));
    settings.setMaximumReachMeters(80);
    assertEquals(80, settings.getMaximumReachMeters());
  }

  /** YAML text works as a source as a file with the same content does */
  @Test
  public void testYamlTextAsASource() throws IOException {
    assertEquals(50,
        load(text("test:\n  maximumReachMeters: 50\n")).getMaximumReachMeters());
    assertEquals(50,
        load(file("a.yaml", "test:\n  maximumReachMeters: 50\n")).getMaximumReachMeters());
  }

  /** Text given without the header, under the header of a schema, works as text written with the header */
  @Test
  public void testTextUnderTheHeaderOfASchema() {
    assertEquals(50, load(SettingsSource.ofText(TEST_SCHEMA, "test:\n  maximumReachMeters: 50\n"))
        .getMaximumReachMeters());
    assertEquals("Germany", load(SettingsSource.ofText(TEST_SCHEMA, "country: Germany")).getCountry());
  }

  /** Each value is converted to the type its method takes */
  @Test
  public void testValuesConverted() {
    var settings = load(text("test:\n  name: some text\n  enabled: true\n  seed: 12345678901\n  " +
        "kind: RAMP_METER\n" +
        "  maximumReachMeters: 60.5\n  nested:\n    steps: 5\n"));
    assertEquals("some text", settings.getName());
    assertTrue(settings.isEnabled());
    assertEquals(12345678901L, settings.getSeed());
    assertEquals(TestKind.RAMP_METER, settings.getKind());
    assertEquals(60.5, settings.getMaximumReachMeters());
    assertEquals(5, settings.getNested().getSteps());
    assertEquals(7L, load(text("test:\n  threshold: 7\n")).getThreshold());
    assertEquals(7.5, load(text("test:\n  threshold: 7.5\n")).getThreshold());
  }

  /** A replacing key given by two files takes the second file's value */
  @Test
  public void testReplacingKeyInTwoFiles() throws IOException {
    var settings = load(file("a.yaml", "test:\n  maximumReachMeters: 50\n"),
        file("b.yaml", "test:\n  maximumReachMeters: 80\n"));
    assertEquals(80, settings.getMaximumReachMeters());
  }

  /** An adding key given by two files adds the entries of both */
  @Test
  public void testAddingKeyInTwoFiles() throws IOException {
    var settings = load(file("a.yaml", "test:\n  excludedIds: [1, 2]\n"),
        file("b.yaml", "test:\n  excludedIds: [3]\n"));
    assertEquals(Set.of(1L, 2L, 3L), settings.getExcludedIds());
  }

  /** An adding key whose method takes several values makes one call per entry, each entry a list */
  @Test
  public void testAddingKeyOfLists() {
    var groups = load(text("test:\n  groups: [[1, 2], [3, 4, 5]]\n")).getGroups();
    assertEquals(2, groups.size());
    assertArrayEquals(new long[] {1, 2}, groups.get(0));
    assertArrayEquals(new long[] {3, 4, 5}, groups.get(1));
  }

  /** A map key given by two files sets each entry, the second file replacing an entry of the same key */
  @Test
  public void testMapKeyInTwoFiles() throws IOException {
    var settings = load(file("a.yaml", "test:\n  kindOverrides: {10: SIGNAL, 11: SIGNAL}\n"),
        file("b.yaml", "test:\n  kindOverrides: {11: RAMP_METER}\n"));
    assertEquals(UserOverride.of(TestKind.SIGNAL), settings.getKindOverrides().get(10L));
    assertEquals(UserOverride.of(TestKind.RAMP_METER), settings.getKindOverrides().get(11L));
  }

  /** Within a section the whole list applies first, then the removals, then the additions, whatever the order */
  @Test
  public void testWholeListThenMinusThenPlus() {
    var settings = load(text("test:\n  types+: [busway]\n  types-: [secondary]\n" +
        "  types: [primary, secondary, tertiary]\n"));
    assertEquals(List.of("primary", "tertiary", "busway"), settings.getTypes());
  }

  /** A value both added and removed in one source is a problem */
  @Test
  public void testValueAddedAndRemovedIsAProblem() {
    var problems = problemsOf(text("test:\n  types+: [busway]\n  types-: [busway]\n"));
    assertEquals(1, problems.size());
    assertEquals(1, count(problems, SettingsProblemKind.ADDED_AND_REMOVED));
  }

  /** A source headed for other settings, without a header, or of a version not known, is refused */
  @Test
  public void testHeaderChecked() {
    assertEquals(1,
        count(problemsOf(SettingsSource.ofText("planitOtherSettings: 1\ntest:\n  name: x\n")),
        SettingsProblemKind.WRONG_HEADER));
    assertEquals(1,
        count(problemsOf(SettingsSource.ofText("test:\n  name: x\n")), SettingsProblemKind.MISSING_HEADER));
    assertEquals(1,
        count(problemsOf(SettingsSource.ofText("planitTestSettings: 2\ntest:\n  name: x\n")),
        SettingsProblemKind.UNKNOWN_VERSION));
  }

  /** Problems across several files are reported together, each naming its source */
  @Test
  public void testSeveralProblemsTogether() throws IOException {
    var first = file("a.yaml", "test:\n  nmae: x\n  maximumReach: 3\n");
    var second = file("b.yaml", "test:\n  kind: signal\n  nested:\n    stepz: 2\n");
    var problems = problemsOf(first, second);
    assertEquals(4, problems.size());
    assertEquals(3, count(problems, SettingsProblemKind.UNKNOWN_KEY));
    assertEquals(1, count(problems, SettingsProblemKind.UNKNOWN_ENUM_VALUE));
    assertEquals(2,
        problems.stream().filter(problem -> problem.getSource().equals(first.getDescription())).count());
  }

  /** A value of the wrong type is a problem; a yes or no value is true or false only, so YAML 1.1 forms are refused */
  @Test
  public void testWrongTypeIsAProblem() {
    assertEquals(1, count(problemsOf(text("test:\n  seed: many\n")), SettingsProblemKind.WRONG_TYPE));
    assertEquals(1, count(problemsOf(text("test:\n  enabled: NO\n")), SettingsProblemKind.WRONG_TYPE));
    assertEquals(1,
        count(problemsOf(text("test:\n  nested:\n    steps: 1.5\n")), SettingsProblemKind.WRONG_TYPE));
    assertEquals(1,
        count(problemsOf(text("test:\n  inputSource: nosuch://x\n")), SettingsProblemKind.WRONG_TYPE));
  }

  /** A value the method refuses is a problem naming its source and the path of its key */
  @Test
  public void testRefusedValueIsAProblem() throws IOException {
    var source = file("a.yaml", "test:\n  nested:\n    steps: 0\n");
    var problems = problemsOf(source);
    assertEquals(1, count(problems, SettingsProblemKind.VALUE_REFUSED));
    assertEquals(source.getDescription(), problems.get(0).getSource());
    assertEquals("test.nested.steps", problems.get(0).getSubject());
  }

  /** A key given twice in one section is a problem */
  @Test
  public void testDuplicateKeyIsAProblem() {
    assertEquals(1,
        count(problemsOf(text("test:\n  name: a\n  name: b\n")), SettingsProblemKind.DUPLICATE_KEY));
  }

  /** A value tagged with a Java type is not turned into that type, and is a problem */
  @Test
  public void testJavaTypeTagIsAProblem() {
    assertEquals(1, count(problemsOf(text("test:\n  name: !!java.io.File x\n")),
        SettingsProblemKind.UNREADABLE_TEXT));
  }

  /** A file that cannot be read is a problem */
  @Test
  public void testMissingFileIsAProblem() {
    assertEquals(1, count(problemsOf(SettingsSource.ofFile(tempDir.resolve("none.yaml"))),
        SettingsProblemKind.FILE_NOT_READ));
  }

  /**
   * A top level section the settings made do not take is a problem, and so is a key outside the schema; a top level
   * value their constructor takes is not
   */
  @Test
  public void testTopLevelKeyNotTakenIsAProblem() {
    var problems = problemsOf(text("country: Australia\nother:\n  name: x\nmissing: 1\n"));
    assertEquals(2, problems.size());
    assertEquals(2, count(problems, SettingsProblemKind.UNKNOWN_KEY));
  }

  /** Settings holding the settings of the sections, rather than filling one, have each filled through its getter */
  @Test
  public void testSectionsThroughGetters() {
    var holder = new SettingsYamlLoader(TEST_SCHEMA, List.of(text("test:\n  name: x\nother:\n  name: y\n")))
        .create(TestHolderSettings.class);
    assertEquals("x", holder.getTest().getName());
    assertEquals("y", holder.getOther().getName());
  }

  /**
   * A class the schema has no section for, or whose constructors take top level values in a way the annotation does not
   * allow, is refused, being a mistake in the code
   */
  @Test
  public void testClassesItCannotMakeRefused() {
    var loader = new SettingsYamlLoader(TEST_SCHEMA, List.of(text("test: {}\n")));
    assertThrows(PlanItRunTimeException.class, () -> loader.create(TestNestedSettings.class));
    assertThrows(PlanItRunTimeException.class, () -> loader.create(TestTwoTopLevelValueConstructors.class));
    assertThrows(PlanItRunTimeException.class, () -> loader.create(TestPartlyTopLevelValueConstructor.class));
    assertThrows(PlanItRunTimeException.class, () -> loader.create(TestUnconvertibleTopLevelValue.class));
  }

  /** A relative path resolves against the folder of the file it is in, and in text against the working folder */
  @Test
  public void testRelativePaths() throws IOException {
    var fromFile = load(file("config/a.yaml", "test:\n  inputFile: data/x.pbf\n")).getInputFile();
    assertEquals(tempDir.resolve("config/data/x.pbf").normalize(), fromFile);
    var fromText = load(text("test:\n  inputFile: data/x.pbf\n")).getInputFile();
    assertEquals(Path.of("").toAbsolutePath().resolve("data/x.pbf").normalize(), fromText);
    var settings =
        load(file("config/b.yaml", "test:\n  outputFolder: out\n  inputSource: data/x.pbf\n"));
    assertEquals(tempDir.resolve("config/out").normalize().toFile(), settings.getOutputFolder());
    assertEquals(tempDir.resolve("config/data/x.pbf").normalize().toUri().toURL(), settings.getInputSource());
  }

  /** A location with a scheme, such as https, is taken as written */
  @Test
  public void testLocationWithScheme() {
    var settings = load(text("test:\n  inputSource: https://example.org/x.pbf\n"));
    assertEquals("https://example.org/x.pbf", settings.getInputSource().toString());
  }

  /** An override entry is written plainly or with a reason, also when its value is a small section */
  @Test
  public void testOverrideEntries() {
    var settings = load(text("test:\n" +
        "  kindOverrides:\n    10: SIGNAL\n    11: {value: RAMP_METER, reason: \"on site 2026-10-30\"}\n" +
        "  lanesOverrides:\n    7: {forward: 1}\n" +
        "    8: {value: {forward: 2, backward: 2}, reason: \"checked on imagery\"}\n"));
    assertEquals(UserOverride.of(TestKind.SIGNAL), settings.getKindOverrides().get(10L));
    assertEquals(
        UserOverride.of(TestKind.RAMP_METER, "on site 2026-10-30"), settings.getKindOverrides().get(11L));
    assertEquals(UserOverride.of(new TestLanes(1, null)), settings.getLanesOverrides().get(7L));
    assertEquals(
        UserOverride.of(new TestLanes(2, 2), "checked on imagery"),
        settings.getLanesOverrides().get(8L));
  }

  /** A key's former name is still applied, with one warning */
  @Test
  public void testFormerKeyApplied() {
    var loader = new SettingsYamlLoader(TEST_SCHEMA, List.of(text("test:\n  maximumReachInMeters: 55\n")));
    var settings = loader.create(TestSettings.class);
    assertEquals(55, settings.getMaximumReachMeters());
    assertEquals(1, count(loader.getWarnings(), SettingsProblemKind.FORMER_KEY_USED));
  }

  /**
   * A value at the top level goes to the constructor taking it, the last source giving it winning; without it, the
   * constructor taking nothing makes the settings
   */
  @Test
  public void testTopLevelValueGoesToTheConstructor() {
    var settings = load(text("country: Australia\n"), text("country: Germany\n"), text("test:\n  name: x\n"));
    assertEquals("Germany", settings.getCountry());
    assertEquals("x", settings.getName());
    assertNull(load(text("test:\n  name: x\n")).getCountry());
  }

  /**
   * A key of the class giving the header, above the sections, sits at the top level and applies to the settings of
   * every section, each made its own value by the converter of its type
   */
  @Test
  public void testTopLevelKeyAppliesToEverySection() {
    var holder = loadTopLevel("range: {min: 1, max: 5}\nnetwork:\n  name: x\n");
    assertEquals(new TestRange(1, 5), holder.getNetwork().getRange());
    assertEquals(new TestRange(1, 5), holder.getTransport().getRange());
    assertNotSame(holder.getNetwork().getRange(), holder.getTransport().getRange());
    assertEquals("x", holder.getNetwork().getName());
  }

  /** A key of the top level given inside a section is not a key of that section */
  @Test
  public void testTopLevelKeyInASectionIsAProblem() {
    SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_KEY,
        () -> loadTopLevel("network:\n  range: {min: 1, max: 5}\n"));
  }

  /** A value the converter of its type refuses is a problem, once, though the settings of two sections take the key */
  @Test
  public void testValueTheConverterRefusesIsAProblem() {
    SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.VALUE_REFUSED,
        () -> loadTopLevel("range: {min: 5, max: 1}\n"));
  }

  /**
   * The keys of a section apply in the order of the source, the forms of one list kept together, whole, then minus,
   * then plus, where the first of them is written: here types+ written first brings its list ahead of name
   */
  @Test
  public void testKeysApplyInTheOrderOfTheSource() {
    assertEquals(List.of("first.types", "first.types-", "first.types+", "first.name"),
        appliedOrderOf("first:\n  types+: [a]\n  name: n\n  types: [b]\n  types-: [c]\n"));
  }

  /**
   * The nested sections of a section apply after its keys, in the order settings are written out in, level first,
   * whatever the order of the source, so the more general settings are always given first
   */
  @Test
  public void testNestedSectionsApplyAfterTheKeysInAFixedOrder() {
    assertEquals(List.of("first.name", "standard.value", "rare.value"),
        appliedOrderOf("first:\n  rare: {value: r}\n  standard: {value: s}\n  name: n\n"));
  }

  /**
   * The keys at the top level apply first, to every section, and the sections then apply in the order of the schema,
   * whatever the order of the source
   */
  @Test
  public void testTopLevelKeysApplyBeforeTheSectionsInTheOrderOfTheSchema() {
    assertEquals(List.of("mark", "mark", "first.name", "second.name"),
        appliedOrderOf("second:\n  name: b\nfirst:\n  name: n\nmark: m\n"));
  }

  /**
   * Settings filling no section take every key of their class at the top level, a key declared on a class above the
   * one giving the header included
   */
  @Test
  public void testKeyOfABaseClassAtTheTopLevel() {
    var settings = createFromText(FLAT_TEST_SCHEMA, TestFlatSettings.class, "outputDirectory: out\nfileName: a.xml\n");
    assertEquals("out", settings.getOutputDirectory());
    assertEquals("a.xml", settings.getFileName());
    var nestedSettings = createFromText(FLAT_TEST_SCHEMA, TestFlatNestedSettings.class,
        "outputDirectory: out\nremoveDangling: false\n");
    assertEquals("out", nestedSettings.getOutputDirectory());
    assertFalse(nestedSettings.isRemoveDangling());
  }

  /** A key of the class of a section stays a key of that section: at the top level it is no key */
  @Test
  public void testSectionKeyAtTheTopLevelIsAProblem() {
    SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_KEY,
        () -> loadTopLevel("name: x\n"));
  }

  /** A coordinate reference system is given by its code */
  @Test
  public void testCoordinateReferenceSystemByItsCode() {
    var settings = createFromText(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class,
        "destinationCrs: EPSG:28356\n");
    assertEquals(PlanitCrsUtils.createCoordinateReferenceSystem("EPSG:28356"), settings.getDestinationCrs());
  }

  /** A code naming no coordinate reference system is one problem, of that key */
  @Test
  public void testUnknownCoordinateReferenceSystemIsAProblem() {
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.WRONG_TYPE,
        () -> createFromSources(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class,
            SettingsSource.ofText(VALUE_TYPE_TEST_SCHEMA, "destinationCrs: EPSG:999999\n")));
    assertEquals("destinationCrs", problem.getSubject());
  }

  /** A decimal format is given by its pattern */
  @Test
  public void testDecimalFormatByItsPattern() {
    var settings = createFromText(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class,
        "decimalFormat: \"#.###\"\n");
    assertEquals(new DecimalFormat("#.###"), settings.getDecimalFormat());
  }

  /** A duration is given as its value and unit in one key */
  @Test
  public void testDurationByItsValueAndUnit() {
    var settings = createFromText(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class,
        "timePeriodDuration: {value: 30, unit: MINUTE}\n");
    assertEquals(DurationWithUnit.of(30, Unit.MINUTE), settings.getTimePeriodDuration());
  }

  /**
   * A duration missing its unit, of a unit that is no time unit, with a field other than its value and unit, or with a
   * value that is no number is one problem, of that key
   */
  @Test
  public void testDurationNotGivenByItsValueAndUnitIsAProblem() {
    for (var duration : List.of("{value: 30}", "{value: 30, unit: DAY}", "{value: 30, unit: MINUTE, from: 8}",
        "{value: half, unit: HOUR}")) {
      var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.VALUE_REFUSED,
          () -> createFromText(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class,
              "timePeriodDuration: " + duration + "\n"));
      assertEquals("timePeriodDuration", problem.getSubject(), duration);
    }
  }

  /** A later source giving a duration replaces its value and its unit together */
  @Test
  public void testLaterSourceReplacesValueAndUnitOfADuration() {
    var settings = createFromSources(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class,
        SettingsSource.ofText(VALUE_TYPE_TEST_SCHEMA, "timePeriodDuration: {value: 2, unit: HOUR}\n"),
        SettingsSource.ofText(VALUE_TYPE_TEST_SCHEMA, "timePeriodDuration: {value: 30, unit: MINUTE}\n"));
    assertEquals(DurationWithUnit.of(30, Unit.MINUTE), settings.getTimePeriodDuration());
  }

  /**
   * A value at the top level a constructor takes as an enum is converted to its constant, the settings made with it;
   * without it, the constructor taking nothing makes them
   */
  @Test
  public void testTopLevelValueConvertedToTheTypeTheConstructorTakes() {
    var settings = createFromText(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class,
        "kind: RAMP_METER\nseparator: \";\"\n");
    assertEquals(TestKind.RAMP_METER, settings.getKind());
    assertEquals(';', settings.getSeparator());
    assertNull(createFromText(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class, "separator: \";\"\n").getKind());
  }

  /**
   * A value at the top level that does not convert to the type the constructor takes is one problem, of that key and
   * the source giving it, also when a later source gives a value that does
   */
  @Test
  public void testTopLevelValueThatDoesNotConvertIsAProblem() {
    var wrong = SettingsSource.ofText(VALUE_TYPE_TEST_SCHEMA, "kind: RAMP\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_ENUM_VALUE,
        () -> createFromSources(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class, wrong,
            SettingsSource.ofText(VALUE_TYPE_TEST_SCHEMA, "kind: SIGNAL\n")));
    assertEquals("kind", problem.getSubject());
    assertEquals(wrong.getDescription(), problem.getSource());
  }

  /** A polygon is given as a box by its edges, in degrees */
  @Test
  public void testPolygonAsABox() {
    var settings = createFromText(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class,
        "boundingArea: {box: {west: 151.1, east: 151.3, south: -33.95, north: -33.8}}\n");
    var expected = PlanitJtsUtils.create2DPolygon(new Envelope(151.1, 151.3, -33.95, -33.8));
    assertTrue(expected.equalsTopo(settings.getBoundingArea()), settings.getBoundingArea().toText());
  }

  /** A polygon is given as WKT, in degrees */
  @Test
  public void testPolygonAsWkt() {
    var wkt = "POLYGON ((151.1 -33.95, 151.3 -33.95, 151.3 -33.8, 151.1 -33.8, 151.1 -33.95))";
    var settings = createFromText(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class,
        "boundingArea: {polygon: \"" + wkt + "\"}\n");
    assertTrue(PlanitJtsUtils.createPolygonFromWkt(wkt).equalsTopo(settings.getBoundingArea()));
  }

  /**
   * A polygon given in both forms, in neither, in another form, as a box missing edges or as WKT that is no polygon is
   * one problem, of that key
   */
  @Test
  public void testPolygonNotGivenAsABoxOrAPolygonIsAProblem() {
    var box = "box: {west: 151.1, east: 151.3, south: -33.95, north: -33.8}";
    for (var area : List.of("{" + box + ", polygon: \"POLYGON ((0 0, 1 0, 1 1, 0 0))\"}", "{}",
        "{circle: {radius: 5}}", "{box: {west: 151.1, east: 151.3}}", "{polygon: \"POINT (1 1)\"}")) {
      var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.VALUE_REFUSED,
          () -> createFromText(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class, "boundingArea: " + area + "\n"));
      assertEquals("boundingArea", problem.getSubject(), area);
    }
  }

  /** A coordinate is given by its latitude and longitude, in degrees, the longitude its x */
  @Test
  public void testCoordinateByItsLatitudeAndLongitude() {
    var settings = createFromText(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class,
        "location: {latitude: -33.86, longitude: 151.21}\n");
    assertEquals(new Coordinate(151.21, -33.86), settings.getLocation());
  }

  /** A coordinate missing its latitude, with a field of another name or a value that is no number is one problem */
  @Test
  public void testCoordinateNotGivenByItsLatitudeAndLongitudeIsAProblem() {
    for (var location : List.of("{longitude: 151.21}", "{latitude: -33.86, longitude: 151.21, height: 3}",
        "{latitude: south, longitude: 151.21}")) {
      var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.VALUE_REFUSED,
          () -> createFromText(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class, "location: " + location + "\n"));
      assertEquals("location", problem.getSubject(), location);
    }
  }

  /** Corrections of coordinates by id are written plainly or with a reason */
  @Test
  public void testCorrectionsOfCoordinatesWithReasons() {
    var settings = createFromText(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class, "locationOverrides:\n" +
        "  a1: {value: {latitude: -33.86, longitude: 151.21}, reason: \"moved off the road\"}\n" +
        "  b2: {latitude: -33.87, longitude: 151.2}\n");
    assertEquals(UserOverride.of(new Coordinate(151.21, -33.86), "moved off the road"),
        settings.getLocationOverrides().get("a1"));
    assertEquals(UserOverride.of(new Coordinate(151.2, -33.87)), settings.getLocationOverrides().get("b2"));
  }

  /** Periods of the day are given as clock times, each start time with its end time */
  @Test
  public void testClockTimesAsKeysAndValues() {
    var settings = createFromText(VALUE_TYPE_TEST_SCHEMA, TestValueTypeSettings.class,
        "periods: {\"06:00\": \"09:59:59\", \"16:00\": \"18:00\"}\n");
    assertEquals(Map.of(LocalTime.of(6, 0), LocalTime.of(9, 59, 59), LocalTime.of(16, 0), LocalTime.of(18, 0)),
        settings.getPeriods());
  }

  /**
   * A section naming a file takes the keys at the file's top level, as it takes them given inline, a relative path in
   * the file resolving against the file's own folder
   */
  @Test
  public void testSectionKeysFromTheFileItNames() throws IOException {
    file("config/shared/test_keys.yaml", "name: x\nmaximumReachMeters: 50\ninputFile: data/x.pbf\n");
    var settings = load(file("config/a.yaml", "test: shared/test_keys.yaml\n"));
    var inline = load(file("config/b.yaml", "test:\n  name: x\n  maximumReachMeters: 50\n"));
    assertEquals(inline.getName(), settings.getName());
    assertEquals(inline.getMaximumReachMeters(), settings.getMaximumReachMeters());
    assertEquals(tempDir.resolve("config/shared/data/x.pbf").normalize(), settings.getInputFile());
  }

  /** A section nested in a section names a file as a section at the top level does */
  @Test
  public void testNestedSectionKeysFromTheFileItNames() throws IOException {
    file("steps.yaml", "steps: 7\n");
    assertEquals(7, load(file("a.yaml", "test:\n  nested: steps.yaml\n")).getNested().getSteps());
  }

  /** A section given a list of a file and inline keys applies them in order, so the inline value wins */
  @Test
  public void testSectionFileAndInlineKeysApplyInOrder() throws IOException {
    file("test_keys.yaml", "name: x\nmaximumReachMeters: 50\n");
    var settings = load(file("a.yaml", "test: [test_keys.yaml, {name: y}]\n"));
    assertEquals("y", settings.getName());
    assertEquals(50, settings.getMaximumReachMeters());
  }

  /** One file serves every section holding its keys */
  @Test
  public void testOneFileForTwoSections() throws IOException {
    file("names.yaml", "name: shared\n");
    var holder = new SettingsYamlLoader(TEST_SCHEMA, List.of(file("a.yaml", "test: names.yaml\nother: names.yaml\n")))
        .create(TestHolderSettings.class);
    assertEquals("shared", holder.getTest().getName());
    assertEquals("shared", holder.getOther().getName());
  }

  /** A key in a file a section names that the section does not hold is a problem naming the file and the key */
  @Test
  public void testKeyTheSectionDoesNotHoldInItsFileIsAProblem() throws IOException {
    var sectionFile = file("test_keys.yaml", "missing: 1\n");
    var namingFile = file("a.yaml", "test: test_keys.yaml\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.UNKNOWN_KEY,
        () -> load(namingFile));
    assertEquals(sectionFile.getDescription(), problem.getSource());
    assertEquals("test.missing", problem.getSubject());
  }

  /** A file a section names that is missing, or headed for other settings, is a problem naming that file */
  @Test
  public void testSectionFileMissingOrOfOtherSettingsIsAProblem() throws IOException {
    assertEquals(1, count(problemsOf(file("a.yaml", "test: none.yaml\n")), SettingsProblemKind.FILE_NOT_READ));
    var otherHeader = writeFile("other.yaml", "planitOtherSettings: 1\nname: x\n");
    var namingFile = file("b.yaml", "test: other.yaml\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.WRONG_HEADER,
        () -> load(namingFile));
    assertEquals(otherHeader.getDescription(), problem.getSource());
  }

  /**
   * A file a section names that names back a file being read, itself or through another section's file, is one
   * problem, found in the file naming back, and no settings are made
   */
  @Test
  public void testSectionFilesNamingEachOtherIsAProblem() throws IOException {
    var namingItself = file("a.yaml", "test: a.yaml\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.FILE_REFERENCE_LOOP,
        () -> load(namingItself));
    assertEquals(namingItself.getDescription(), problem.getSource());

    var namingBack = file("test_keys.yaml", "nested: b.yaml\n");
    var first = file("b.yaml", "test: test_keys.yaml\n");
    problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.FILE_REFERENCE_LOOP,
        () -> load(first));
    assertEquals(namingBack.getDescription(), problem.getSource());
  }

  /** An entry of a section's list that is neither a path nor keys is a problem of that entry, and no entry applies */
  @Test
  public void testSectionListEntryNeitherPathNorKeysIsAProblem() throws IOException {
    file("test_keys.yaml", "name: x\n");
    var namingFile = file("a.yaml", "test: [test_keys.yaml, [x]]\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.WRONG_TYPE,
        () -> load(namingFile));
    assertEquals("test[1]", problem.getSubject());
  }

  /** The files a file names at its top level apply before its own keys, so its own keys win */
  @Test
  public void testOwnKeysWinOverTheFilesNamedAtTheTopLevel() throws IOException {
    file("run/full.yaml", "test:\n  inputFile: sample\n  name: full\n");
    var settings = load(
        file("run/sample_10perc.yaml", "settingsFiles: full.yaml\ntest:\n  inputFile: sample_10perc\n"));
    assertEquals(tempDir.resolve("run/sample_10perc").normalize(), settings.getInputFile());
    assertEquals("full", settings.getName());
  }

  /** A file naming files at its top level gives the settings of those files and then itself, stacked in that order */
  @Test
  public void testFilesNamedAtTheTopLevelSameAsStacking() throws IOException {
    var first = file("a.yaml", "test:\n  name: a\n  excludedIds: [1]\n");
    var second = file("b.yaml", "test:\n  maximumReachMeters: 50\n  excludedIds: [2]\n");
    var own = file("own.yaml", "test:\n  name: own\n  excludedIds: [3]\n");
    var stacked = load(first, second, own);
    var named = load(file("naming.yaml", "settingsFiles: [a.yaml, b.yaml]\ntest:\n  name: own\n  excludedIds: [3]\n"));
    assertEquals(stacked.getName(), named.getName());
    assertEquals(stacked.getMaximumReachMeters(), named.getMaximumReachMeters());
    assertEquals(stacked.getExcludedIds(), named.getExcludedIds());
  }

  /**
   * A value a constructor takes, given in a file named at the top level, makes the settings when the file naming it
   * gives none, and gives way to the value the file naming it gives, as with the files stacked
   */
  @Test
  public void testConstructorValueFromAFileNamedAtTheTopLevel() throws IOException {
    file("base.yaml", "country: Australia\n");
    assertEquals("Australia", load(file("a.yaml", "settingsFiles: base.yaml\ntest:\n  name: x\n")).getCountry());
    assertEquals("Germany", load(file("b.yaml", "settingsFiles: base.yaml\ncountry: Germany\n")).getCountry());
  }

  /** Files naming each other at their top level are one problem, found in the file naming back */
  @Test
  public void testFilesNamingEachOtherAtTheTopLevelIsAProblem() throws IOException {
    var namingBack = file("b.yaml", "settingsFiles: a.yaml\n");
    var first = file("a.yaml", "settingsFiles: b.yaml\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.FILE_REFERENCE_LOOP,
        () -> load(first));
    assertEquals(namingBack.getDescription(), problem.getSource());
  }

  /** A file named at the top level that is headed for other settings is a problem naming that file */
  @Test
  public void testFileNamedAtTheTopLevelOfOtherSettingsIsAProblem() throws IOException {
    var otherHeader = writeFile("other.yaml", "planitOtherSettings: 1\n");
    var namingFile = file("a.yaml", "settingsFiles: other.yaml\n");
    var problem = SettingsYamlAssertionUtils.assertThrowsOneSettingsProblem(SettingsProblemKind.WRONG_HEADER,
        () -> load(namingFile));
    assertEquals(otherHeader.getDescription(), problem.getSource());
  }

  /** A file a section names can itself name files at its top level, applied before its own keys */
  @Test
  public void testSectionFileNamingFilesAtItsTopLevel() throws IOException {
    file("base_keys.yaml", "name: base\nmaximumReachMeters: 50\n");
    file("test_keys.yaml", "settingsFiles: base_keys.yaml\nname: own\n");
    var settings = load(file("a.yaml", "test: test_keys.yaml\n"));
    assertEquals("own", settings.getName());
    assertEquals(50, settings.getMaximumReachMeters());
  }

  /** Settings made from a file naming files at its top level are written out with their values, naming no file */
  @Test
  public void testFilesNamedAtTheTopLevelAreNotWrittenOut() throws IOException {
    file("base.yaml", "test:\n  name: base\n");
    var settings = load(file("a.yaml", "settingsFiles: base.yaml\ntest:\n  maximumReachMeters: 50\n"));
    var written = new SettingsYamlWriter(TEST_SCHEMA, settings, SettingsFileContentType.ALL_KEYS, false, false,
        tempDir.resolve("written.yaml")).toString();
    assertFalse(written.contains("settingsFiles"));
    assertTrue(written.contains("name: base"));
  }

  /** A settings class declaring a key by the name a file names files with is refused, being a mistake in the code */
  @Test
  public void testKeyNamedAsTheKeyNamingFilesRefused() {
    assertThrows(PlanItRunTimeException.class, () -> new SettingsYamlLoader(
        new SettingsSchema(TestSettingsFilesKeySettings.class),
        List.of(SettingsSource.ofText("planitSettingsFilesKeyTestSettings: 1\n")))
        .create(TestSettingsFilesKeySettings.class));
  }
}
