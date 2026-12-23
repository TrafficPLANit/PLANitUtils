package org.goplanit.utils;

import org.goplanit.utils.containers.RawValueUtils;
import org.goplanit.utils.misc.FileUtils;
import org.goplanit.utils.settings.CoordinateSettingsConverter;
import org.goplanit.utils.settings.DurationWithUnitSettingsConverter;
import org.goplanit.utils.settings.PolygonSettingsConverter;
import org.goplanit.utils.settings.SettingsSchema;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsValueConverter;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.settings.UserOverride;
import org.goplanit.utils.settings.YamlWriteSettingsSupport;
import org.goplanit.utils.settings.annotations.NestedSettingsKey;
import org.goplanit.utils.settings.annotations.SettingsHeader;
import org.goplanit.utils.settings.annotations.SettingsKeyEffect;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsRead;
import org.goplanit.utils.settings.annotations.SettingsTopLevelValue;
import org.goplanit.utils.settings.annotations.SettingsSection;
import org.goplanit.utils.settings.annotations.SettingsWrite;
import org.goplanit.utils.unit.DurationWithUnit;
import org.goplanit.utils.unit.Unit;
import org.junit.jupiter.api.io.TempDir;
import org.geotools.api.referencing.crs.CoordinateReferenceSystem;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Polygon;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.text.DecimalFormat;
import java.nio.file.Path;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The settings classes, schemas and helpers the tests of settings files share: small settings classes, each made for
 * a group of scenarios, the schema of each group, and the helpers making settings from sources
 * <p>
 * The loader and the writer are tested on the same settings, as what the writer writes the loader must read back
 * the same, so their tests extend this class rather than each holding a copy. Each group of classes has one schema:
 * the test settings with a key of each kind the loader handles, the top level test settings with keys and values at
 * the top level shared by their sections, the order test settings recording the order keys apply in, the flat test
 * settings filling no section, and the value type test settings with keys of types given as one text or made by a
 * converter.
 * </p>
 *
 * @author markr
 */
public abstract class SettingsTestFixtures {

  /** Kinds a test setting can take */
  public enum TestKind {
    SIGNAL,
    RAMP_METER
  }

  /** Lanes in two directions: a small section, used as the value of a map key */
  public static final class TestLanes {

    /** lanes forward, null when not given */
    private Integer forward;

    /** lanes backward, null when not given */
    private Integer backward;

    /** Constructor without lanes */
    public TestLanes() {
    }

    /**
     * Constructor
     *
     * @param forward lanes forward
     * @param backward lanes backward
     */
    public TestLanes(Integer forward, Integer backward) {
      this.forward = forward;
      this.backward = backward;
    }

    /** @return lanes forward */
    @SettingsRead(key = "forward")
    public Integer getForward() {
      return forward;
    }

    /** @param forward lanes forward */
    @SettingsWrite(key = "forward", level = SettingsKeyLevel.UNCOMMON, description = "Lanes forward")
    public void setForward(Integer forward) {
      this.forward = forward;
    }

    /** @return lanes backward */
    @SettingsRead(key = "backward")
    public Integer getBackward() {
      return backward;
    }

    /** @param backward lanes backward */
    @SettingsWrite(key = "backward", level = SettingsKeyLevel.UNCOMMON, description = "Lanes backward")
    public void setBackward(Integer backward) {
      this.backward = backward;
    }

    @Override
    public boolean equals(Object other) {
      return other instanceof TestLanes && Objects.equals(forward, ((TestLanes) other).forward) &&
          Objects.equals(backward, ((TestLanes) other).backward);
    }

    @Override
    public int hashCode() {
      return Objects.hash(forward, backward);
    }
  }

  /** Nested settings, the section {@code nested} of the test settings */
  public static final class TestNestedSettings {

    /** number of search steps, at least one */
    private int steps = 3;

    /** @return number of search steps */
    @SettingsRead(key = "steps")
    public int getSteps() {
      return steps;
    }

    /** @param steps number of search steps, at least one */
    @SettingsWrite(key = "steps", level = SettingsKeyLevel.RARE, description = "Search steps")
    public void setSteps(int steps) {
      if (steps < 1) {
        throw new IllegalArgumentException("Steps must be at least one, found " + steps);
      }
      this.steps = steps;
    }
  }

  /** Settings with a key of each kind the loader handles, the section {@code test}, made with a country or without */
  @SettingsHeader(key = "planitTestSettings", version = 1)
  @SettingsSection(key = "test", level = SettingsKeyLevel.STANDARD,
      description = "Settings with a key of each kind the loader handles")
  public static final class TestSettings {

    /** Default of the reach */
    public static final double DEFAULT_MAXIMUM_REACH_METERS = 40;

    /** the country made with, null when made without */
    private String country;

    /** a distance */
    private double maximumReachMeters = DEFAULT_MAXIMUM_REACH_METERS;

    /** a text */
    private String name = "default";

    /** a yes or no choice */
    private boolean enabled = false;

    /** a whole number */
    private long seed = 42;

    /** an enum value */
    private TestKind kind = TestKind.SIGNAL;

    /** a path */
    private Path inputFile;

    /** a folder */
    private File outputFolder;

    /** a location, on disk or on the web */
    private URL inputSource;

    /** a number, whole or decimal */
    private Number threshold;

    /** a list replaced whole, or added to and removed from */
    private final List<String> types = new ArrayList<>(List.of("primary", "secondary"));

    /** ids added one at a time */
    private final Set<Long> excludedIds = new TreeSet<>();

    /** groups of ids added one group at a time */
    private final List<long[]> groups = new ArrayList<>();

    /** kinds overridden by id */
    private final Map<Long, UserOverride<TestKind>> kindOverrides = new TreeMap<>();

    /** lanes overridden by id */
    private final Map<Long, UserOverride<TestLanes>> lanesOverrides = new TreeMap<>();

    /** nested settings */
    private final TestNestedSettings nested = new TestNestedSettings();

    /** Constructor without a country */
    public TestSettings() {
    }

    /** @param country made with, a value at the top level */
    public TestSettings(
        @SettingsTopLevelValue(key = "country", description = "The country the settings are made for") String country) {
      this.country = country;
    }

    /** @return the country made with, null when made without */
    @SettingsRead(key = "country")
    public String getCountry() {
      return country;
    }

    /** @return the distance */
    @SettingsRead(key = "maximumReachMeters")
    public double getMaximumReachMeters() {
      return maximumReachMeters;
    }

    /** @param maximumReachMeters the distance */
    @SettingsWrite(key = "maximumReachMeters", formerKeys = {"maximumReachInMeters"}, level = SettingsKeyLevel.UNCOMMON,
        description = "A distance in metres")
    public void setMaximumReachMeters(double maximumReachMeters) {
      this.maximumReachMeters = maximumReachMeters;
    }

    /** @return the text */
    @SettingsRead(key = "name")
    public String getName() {
      return name;
    }

    /** @param name the text */
    @SettingsWrite(key = "name", level = SettingsKeyLevel.STANDARD, description = "A text")
    public void setName(String name) {
      this.name = name;
    }

    /** @return the choice */
    @SettingsRead(key = "enabled")
    public boolean isEnabled() {
      return enabled;
    }

    /** @param enabled the choice */
    @SettingsWrite(key = "enabled", level = SettingsKeyLevel.COMMON, description = "A yes or no choice")
    public void setEnabled(boolean enabled) {
      this.enabled = enabled;
    }

    /** @return the whole number */
    @SettingsRead(key = "seed")
    public long getSeed() {
      return seed;
    }

    /** @param seed the whole number */
    @SettingsWrite(key = "seed", level = SettingsKeyLevel.RARE, description = "A whole number")
    public void setSeed(long seed) {
      this.seed = seed;
    }

    /** @return the enum value */
    @SettingsRead(key = "kind")
    public TestKind getKind() {
      return kind;
    }

    /** @param kind the enum value */
    @SettingsWrite(key = "kind", level = SettingsKeyLevel.COMMON, description = "An enum value")
    public void setKind(TestKind kind) {
      this.kind = kind;
    }

    /** @return the path */
    @SettingsRead(key = "inputFile")
    public Path getInputFile() {
      return inputFile;
    }

    /** @param inputFile the path */
    @SettingsWrite(key = "inputFile", level = SettingsKeyLevel.STANDARD, description = "A path")
    public void setInputFile(Path inputFile) {
      this.inputFile = inputFile;
    }

    /** @return the folder */
    @SettingsRead(key = "outputFolder")
    public File getOutputFolder() {
      return outputFolder;
    }

    /** @param outputFolder the folder */
    @SettingsWrite(key = "outputFolder", level = SettingsKeyLevel.STANDARD, description = "A folder")
    public void setOutputFolder(File outputFolder) {
      this.outputFolder = outputFolder;
    }

    /** @return the location */
    @SettingsRead(key = "inputSource")
    public URL getInputSource() {
      return inputSource;
    }

    /** @param inputSource the location */
    @SettingsWrite(key = "inputSource", level = SettingsKeyLevel.STANDARD, description = "A location")
    public void setInputSource(URL inputSource) {
      this.inputSource = inputSource;
    }

    /** @return the number */
    @SettingsRead(key = "threshold")
    public Number getThreshold() {
      return threshold;
    }

    /** @param threshold the number */
    @SettingsWrite(key = "threshold", level = SettingsKeyLevel.UNCOMMON, description = "A whole or decimal number")
    public void setThreshold(Number threshold) {
      this.threshold = threshold;
    }

    /** @return the types */
    @SettingsRead(key = "types")
    public List<String> getTypes() {
      return Collections.unmodifiableList(types);
    }

    /** @param types replacing the types */
    @SettingsWrite(key = "types", level = SettingsKeyLevel.STANDARD, description = "Types, replacing the defaults")
    public void setTypes(List<String> types) {
      this.types.clear();
      this.types.addAll(types);
    }

    /** @param type to add */
    @SettingsWrite(key = "types+", effect = SettingsKeyEffect.ADD_EACH, level = SettingsKeyLevel.STANDARD,
        description = "Types on top")
    public void activateType(String type) {
      if (!types.contains(type)) {
        types.add(type);
      }
    }

    /** @param type to remove */
    @SettingsWrite(key = "types-", effect = SettingsKeyEffect.REMOVE_EACH, level = SettingsKeyLevel.STANDARD,
        description = "Types left out")
    public void deactivateType(String type) {
      types.remove(type);
    }

    /** @return the excluded ids */
    @SettingsRead(key = "excludedIds")
    public Set<Long> getExcludedIds() {
      return Collections.unmodifiableSet(excludedIds);
    }

    /** @param id to exclude */
    @SettingsWrite(key = "excludedIds", effect = SettingsKeyEffect.ADD_EACH, level = SettingsKeyLevel.UNCOMMON,
        description = "Ids left out")
    public void excludeId(long id) {
      excludedIds.add(id);
    }

    /** @return the groups */
    @SettingsRead(key = "groups")
    public List<long[]> getGroups() {
      return Collections.unmodifiableList(groups);
    }

    /** @param ids of one group */
    @SettingsWrite(key = "groups", effect = SettingsKeyEffect.ADD_EACH, level = SettingsKeyLevel.UNCOMMON,
        description = "Groups of ids, one group per entry")
    public void addGroup(long... ids) {
      groups.add(ids);
    }

    /** @return the kinds overridden */
    @SettingsRead(key = "kindOverrides")
    public Map<Long, UserOverride<TestKind>> getKindOverrides() {
      return Collections.unmodifiableMap(kindOverrides);
    }

    /**
     * @param id to override
     * @param kind to give it
     */
    @SettingsWrite(key = "kindOverrides", effect = SettingsKeyEffect.PUT_EACH, level = SettingsKeyLevel.UNCOMMON,
        description = "Kinds by id, in place of what the input says")
    public void overrideKind(long id, UserOverride<TestKind> kind) {
      kindOverrides.put(id, kind);
    }

    /** @return the lanes overridden */
    @SettingsRead(key = "lanesOverrides")
    public Map<Long, UserOverride<TestLanes>> getLanesOverrides() {
      return Collections.unmodifiableMap(lanesOverrides);
    }

    /**
     * @param id to override
     * @param lanes to give it
     */
    @SettingsWrite(key = "lanesOverrides", effect = SettingsKeyEffect.PUT_EACH, level = SettingsKeyLevel.UNCOMMON,
        description = "Lanes by id, in place of what the input says")
    public void overrideLanes(long id, UserOverride<TestLanes> lanes) {
      lanesOverrides.put(id, lanes);
    }

    /** @return the nested settings */
    @SettingsSection(key = "nested", level = SettingsKeyLevel.RARE,
        description = "Settings nested in the test settings")
    public TestNestedSettings getNested() {
      return nested;
    }
  }

  /** Settings of the section {@code other}, under the same header */
  @SettingsHeader(key = "planitTestSettings", version = 1)
  @SettingsSection(key = "other", level = SettingsKeyLevel.RARE,
      description = "Settings of another section under the same header")
  public static final class TestOtherSettings {

    /** a text */
    private String name = "default";

    /** @return the text */
    @SettingsRead(key = "name")
    public String getName() {
      return name;
    }

    /** @param name the text */
    @SettingsWrite(key = "name", level = SettingsKeyLevel.STANDARD, description = "A text")
    public void setName(String name) {
      this.name = name;
    }
  }

  /** Settings filling no section themselves, holding the settings of both sections */
  public static final class TestHolderSettings {

    /** settings of the section test */
    private final TestSettings test = new TestSettings();

    /** settings of the section other */
    private final TestOtherSettings other = new TestOtherSettings();

    /** @return the settings of the section test */
    public TestSettings getTest() {
      return test;
    }

    /** @return the settings of the section other */
    public TestOtherSettings getOther() {
      return other;
    }
  }

  /** Settings with two constructors taking top level values, which is refused */
  public static final class TestTwoTopLevelValueConstructors {

    /** @param country a top level value */
    public TestTwoTopLevelValueConstructors(
        @SettingsTopLevelValue(key = "country", description = "The country the settings are made for") String country) {
    }

    /**
     * @param country a top level value
     * @param region another top level value
     */
    public TestTwoTopLevelValueConstructors(
        @SettingsTopLevelValue(key = "country", description = "The country the settings are made for") String country,
        @SettingsTopLevelValue(key = "region", description = "The region the settings are made for") String region) {
    }
  }

  /** Settings with a constructor taking a top level value and another value, which is refused */
  public static final class TestPartlyTopLevelValueConstructor {

    /**
     * @param country a top level value
     * @param region not a top level value
     */
    public TestPartlyTopLevelValueConstructor(
        @SettingsTopLevelValue(key = "country", description = "The country the settings are made for") String country,
        String region) {
    }
  }

  /** Settings declaring a key by the name a file names other settings files with, which is refused */
  @SettingsHeader(key = "planitSettingsFilesKeyTestSettings", version = 1)
  @SettingsSection(key = "files", level = SettingsKeyLevel.STANDARD, description = "Settings declaring a refused key")
  public static final class TestSettingsFilesKeySettings {

    /** files, as a key of the settings */
    private List<String> files = new ArrayList<>();

    /** @return the files */
    @SettingsRead(key = "settingsFiles")
    public List<String> getFiles() {
      return files;
    }

    /** @param files the files */
    @SettingsWrite(key = "settingsFiles", level = SettingsKeyLevel.STANDARD, description = "Files")
    public void setFiles(List<String> files) {
      this.files = files;
    }
  }

  /** Settings with a constructor taking a top level value no text converts to, which is refused */
  public static final class TestUnconvertibleTopLevelValue {

    /** @param range a top level value only a converter makes */
    public TestUnconvertibleTopLevelValue(
        @SettingsTopLevelValue(key = "range", description = "The range the settings are made for") TestRange range) {
    }
  }

  /** A range, which cannot change once made, so only a converter can make it from a source */
  public static final class TestRange {

    /** the smallest value */
    private final int min;

    /** the largest value */
    private final int max;

    /**
     * Constructor
     *
     * @param min the smallest value
     * @param max the largest value
     */
    public TestRange(int min, int max) {
      this.min = min;
      this.max = max;
    }

    /** @return the smallest value */
    public int getMin() {
      return min;
    }

    /** @return the largest value */
    public int getMax() {
      return max;
    }

    @Override
    public boolean equals(Object other) {
      return other instanceof TestRange && min == ((TestRange) other).min && max == ((TestRange) other).max;
    }

    @Override
    public int hashCode() {
      return Objects.hash(min, max);
    }
  }

  /** Converter of a range written as {@code {min: 1, max: 5}}, refusing a smallest value above the largest */
  public static final class TestRangeConverter implements SettingsValueConverter<TestRange> {

    @Override
    public Class<TestRange> getValueType() {
      return TestRange.class;
    }

    @Override
    public TestRange fromRawValue(Object rawValue) {
      var fields = RawValueUtils.asMap(rawValue);
      var min = Integer.parseInt(RawValueUtils.asText(fields.get("min")));
      var max = Integer.parseInt(RawValueUtils.asText(fields.get("max")));
      if (min > max) {
        throw new IllegalArgumentException(String.format("Range from %d to %d is empty", min, max));
      }
      return new TestRange(min, max);
    }

    @Override
    public Object toRawValue(TestRange range) {
      return Map.of("min", String.valueOf(range.getMin()), "max", String.valueOf(range.getMax()));
    }
  }

  /**
   * Base of the settings of the top level test sources, giving their header, their key at the top level, a range, and
   * the country their constructor takes
   */
  @SettingsHeader(key = "planitTopLevelTestSettings", version = 1)
  public abstract static class TestTopLevelKeyedSettings {

    /** the country made with, null when made without */
    private final String country;

    /** a range, null when not given */
    private TestRange range;

    /** @param country made with, null for none */
    protected TestTopLevelKeyedSettings(String country) {
      this.country = country;
    }

    /** @return the country made with, null when made without */
    @SettingsRead(key = "country")
    public String getCountry() {
      return country;
    }

    /** @return the range */
    @SettingsRead(key = "range")
    public TestRange getRange() {
      return range;
    }

    /** @param range the range */
    @SettingsWrite(key = "range", level = SettingsKeyLevel.STANDARD, description = "A range")
    public void setRange(TestRange range) {
      this.range = range;
    }
  }

  /**
   * Settings of the section {@code network} of the top level test sources, made for a country or without. They give
   * their schema, so settings of another header holding them read and write them with it
   */
  @SettingsSection(key = "network", level = SettingsKeyLevel.STANDARD, description = "Settings of the network")
  public static final class TestTopLevelNetworkSettings extends TestTopLevelKeyedSettings
      implements YamlWriteSettingsSupport {

    /** a text */
    private String name = "default";

    /** Constructor without a country */
    public TestTopLevelNetworkSettings() {
      super(null);
    }

    /** @param country made with, a value at the top level */
    public TestTopLevelNetworkSettings(
        @SettingsTopLevelValue(key = "country", description = "The country the settings are made for") String country) {
      super(country);
    }

    /** @return the text */
    @SettingsRead(key = "name")
    public String getName() {
      return name;
    }

    /** @param name the text */
    @SettingsWrite(key = "name", level = SettingsKeyLevel.STANDARD, description = "A text")
    public void setName(String name) {
      this.name = name;
    }

    /** @return the schema of the top level test sources */
    @Override
    public SettingsSchema getSettingsSchema() {
      return TOP_LEVEL_TEST_SCHEMA;
    }
  }

  /**
   * Settings of the section {@code transport} of the top level test sources, with no key of their own, made for a
   * country or without
   */
  @SettingsSection(key = "transport", level = SettingsKeyLevel.STANDARD,
      description = "Settings of the transport, with no key of their own")
  public static final class TestTopLevelTransportSettings extends TestTopLevelKeyedSettings {

    /** Constructor without a country */
    public TestTopLevelTransportSettings() {
      super(null);
    }

    /** @param country made with, a value at the top level */
    public TestTopLevelTransportSettings(
        @SettingsTopLevelValue(key = "country", description = "The country the settings are made for") String country) {
      super(country);
    }
  }

  /** Settings filling no section themselves, holding the settings of both sections of the top level test sources */
  public static final class TestTopLevelHolderSettings {

    /** settings of the section network */
    private final TestTopLevelNetworkSettings network = new TestTopLevelNetworkSettings();

    /** settings of the section transport */
    private final TestTopLevelTransportSettings transport = new TestTopLevelTransportSettings();

    /** @return the settings of the section network */
    public TestTopLevelNetworkSettings getNetwork() {
      return network;
    }

    /** @return the settings of the section transport */
    public TestTopLevelTransportSettings getTransport() {
      return transport;
    }
  }

  /**
   * Settings filling the section {@code intermodal} of the top level test sources, naming there the settings files of
   * the settings of both other sections, as intermodal settings do, made for a country they hand those settings
   */
  @SettingsHeader(key = "planitTopLevelTestSettings", version = 1)
  @SettingsSection(key = "intermodal", level = SettingsKeyLevel.STANDARD,
      description = "The settings files of the network and transport settings")
  public static final class TestTopLevelIntermodalSettings {

    /** the country made with, null when made without */
    private final String country;

    /** settings of the section network, made for the same country */
    private final TestTopLevelNetworkSettings network;

    /** settings of the section transport, made for the same country */
    private final TestTopLevelTransportSettings transport;

    /** Constructor without a country */
    public TestTopLevelIntermodalSettings() {
      this.country = null;
      this.network = new TestTopLevelNetworkSettings();
      this.transport = new TestTopLevelTransportSettings();
    }

    /** @param country made with, a value at the top level, handed to the settings of both other sections */
    public TestTopLevelIntermodalSettings(
        @SettingsTopLevelValue(key = "country", description = "The country the settings are made for") String country) {
      this.country = country;
      this.network = new TestTopLevelNetworkSettings(country);
      this.transport = new TestTopLevelTransportSettings(country);
    }

    /** @return the country made with, null when made without */
    @SettingsRead(key = "country")
    public String getCountry() {
      return country;
    }

    /** @return the settings of the section network */
    @NestedSettingsKey(key = "network", level = SettingsKeyLevel.STANDARD,
        description = "The settings file of the network settings")
    public TestTopLevelNetworkSettings getNetwork() {
      return network;
    }

    /** @return the settings of the section transport */
    @NestedSettingsKey(key = "transport", level = SettingsKeyLevel.STANDARD,
        description = "The settings file of the transport settings")
    public TestTopLevelTransportSettings getTransport() {
      return transport;
    }
  }

  /** A section nested in the order test settings, adding to their record when its key is applied */
  public static final class TestOrderNestedSettings {

    /** the record of the keys applied, shared with the settings holding this section */
    private final List<String> calls;

    /** name of this section in the record */
    private final String name;

    /**
     * Constructor
     *
     * @param calls the record to add to
     * @param name of this section in the record
     */
    public TestOrderNestedSettings(List<String> calls, String name) {
      this.calls = calls;
      this.name = name;
    }

    /** @param value a value, recorded as applied */
    @SettingsWrite(key = "value", level = SettingsKeyLevel.RARE, description = "A value")
    public void setValue(String value) {
      calls.add(name + ".value");
    }
  }

  /** Base of the settings of the order test sources: their header, their record and a key at their top level */
  @SettingsHeader(key = "planitOrderTestSettings", version = 1)
  public abstract static class TestOrderKeyedSettings {

    /** the record of the keys applied, in the order applied, shared by every section */
    private final List<String> calls;

    /**
     * Constructor
     *
     * @param calls the record to add to
     */
    protected TestOrderKeyedSettings(List<String> calls) {
      this.calls = calls;
    }

    /**
     * Add a key to the record
     *
     * @param call the key applied
     */
    protected void record(String call) {
      calls.add(call);
    }

    /** @param mark a mark at the top level, recorded as applied */
    @SettingsWrite(key = "mark", level = SettingsKeyLevel.STANDARD, description = "A mark")
    public void setMark(String mark) {
      record("mark");
    }
  }

  /** Settings of the section {@code first} of the order test sources, with a list key and two nested sections */
  @SettingsSection(key = "first", level = SettingsKeyLevel.STANDARD,
      description = "The first section, with a list key and two nested sections")
  public static final class TestOrderFirstSettings extends TestOrderKeyedSettings {

    /** the nested section of level rare */
    private final TestOrderNestedSettings rare;

    /** the nested section of level standard */
    private final TestOrderNestedSettings standard;

    /** @param calls the record to add to */
    public TestOrderFirstSettings(List<String> calls) {
      super(calls);
      this.rare = new TestOrderNestedSettings(calls, "rare");
      this.standard = new TestOrderNestedSettings(calls, "standard");
    }

    /** @param name a text, recorded as applied */
    @SettingsWrite(key = "name", level = SettingsKeyLevel.STANDARD, description = "A text")
    public void setName(String name) {
      record("first.name");
    }

    /** @param types replacing the types, recorded as applied */
    @SettingsWrite(key = "types", level = SettingsKeyLevel.STANDARD, description = "Types")
    public void setTypes(List<String> types) {
      record("first.types");
    }

    /** @param type to add, recorded as applied */
    @SettingsWrite(key = "types+", effect = SettingsKeyEffect.ADD_EACH, level = SettingsKeyLevel.STANDARD,
        description = "Types on top")
    public void activateType(String type) {
      record("first.types+");
    }

    /** @param type to remove, recorded as applied */
    @SettingsWrite(key = "types-", effect = SettingsKeyEffect.REMOVE_EACH, level = SettingsKeyLevel.STANDARD,
        description = "Types left out")
    public void deactivateType(String type) {
      record("first.types-");
    }

    /** @return the nested section of level rare */
    @SettingsSection(key = "rare", level = SettingsKeyLevel.RARE, description = "A nested section of level rare")
    public TestOrderNestedSettings getRare() {
      return rare;
    }

    /** @return the nested section of level standard */
    @SettingsSection(key = "standard", level = SettingsKeyLevel.STANDARD,
        description = "A nested section of level standard")
    public TestOrderNestedSettings getStandard() {
      return standard;
    }
  }

  /** Settings of the section {@code second} of the order test sources */
  @SettingsSection(key = "second", level = SettingsKeyLevel.STANDARD, description = "The second section")
  public static final class TestOrderSecondSettings extends TestOrderKeyedSettings {

    /** @param calls the record to add to */
    public TestOrderSecondSettings(List<String> calls) {
      super(calls);
    }

    /** @param name a text, recorded as applied */
    @SettingsWrite(key = "name", level = SettingsKeyLevel.STANDARD, description = "A text")
    public void setName(String name) {
      record("second.name");
    }
  }

  /** Settings holding both sections of the order test sources, which share one record */
  public static final class TestOrderHolderSettings {

    /** the record of the keys applied, in the order applied */
    private final List<String> calls = new ArrayList<>();

    /** settings of the section first */
    private final TestOrderFirstSettings first = new TestOrderFirstSettings(calls);

    /** settings of the section second */
    private final TestOrderSecondSettings second = new TestOrderSecondSettings(calls);

    /** @return the settings of the section first */
    public TestOrderFirstSettings getFirst() {
      return first;
    }

    /** @return the settings of the section second */
    public TestOrderSecondSettings getSecond() {
      return second;
    }

    /** @return the record of the keys applied, in the order applied */
    public List<String> getCalls() {
      return calls;
    }
  }

  /** Base of the flat test settings, declaring a key above the class giving their header, as converter bases do */
  public abstract static class TestFlatBaseSettings {

    /** a folder, as text */
    private String outputDirectory = "default";

    /** @return the folder */
    @SettingsRead(key = "outputDirectory")
    public String getOutputDirectory() {
      return outputDirectory;
    }

    /** @param outputDirectory the folder */
    @SettingsWrite(key = "outputDirectory", level = SettingsKeyLevel.STANDARD, description = "A folder, as text")
    public void setOutputDirectory(String outputDirectory) {
      this.outputDirectory = outputDirectory;
    }
  }

  /** Settings filling no section, so every key of their class sits at the top level, inherited ones included */
  @SettingsHeader(key = "planitFlatTestSettings", version = 1)
  public static class TestFlatSettings extends TestFlatBaseSettings {

    /** a file name */
    private String fileName = "default.xml";

    /** @return the file name */
    @SettingsRead(key = "fileName")
    public String getFileName() {
      return fileName;
    }

    /** @param fileName the file name */
    @SettingsWrite(key = "fileName", level = SettingsKeyLevel.STANDARD, description = "A file name")
    public void setFileName(String fileName) {
      this.fileName = fileName;
    }
  }

  /**
   * Nested settings, filling no section, with a key of their own besides those of the flat test settings, and the
   * folder key of their base class repeated on an override, as a class does to describe an inherited key for itself
   */
  public static final class TestFlatNestedSettings extends TestFlatSettings {

    /** a yes or no choice */
    private boolean removeDangling = true;

    /** @return the choice */
    @SettingsRead(key = "removeDangling")
    public boolean isRemoveDangling() {
      return removeDangling;
    }

    /** @param removeDangling the choice */
    @SettingsWrite(key = "removeDangling", level = SettingsKeyLevel.UNCOMMON, description = "A yes or no choice")
    public void setRemoveDangling(boolean removeDangling) {
      this.removeDangling = removeDangling;
    }

    /** @param outputDirectory the folder */
    @Override
    @SettingsWrite(key = "outputDirectory", level = SettingsKeyLevel.STANDARD, description = "A folder, as text")
    public void setOutputDirectory(String outputDirectory) {
      super.setOutputDirectory(outputDirectory);
    }
  }

  /** Settings naming the file of the next settings of their own kind, so files can name each other in a loop */
  public static final class TestFlatChainSettings extends TestFlatSettings {

    /** the next settings, made when first asked for */
    private TestFlatChainSettings next;

    /** @return the next settings */
    @NestedSettingsKey(key = "next", level = SettingsKeyLevel.RARE,
        description = "The settings file of the next settings")
    public TestFlatChainSettings getNext() {
      if (next == null) {
        next = new TestFlatChainSettings();
      }
      return next;
    }
  }

  /**
   * Settings holding two nested settings, each made from the file a key names, as intermodal settings hold theirs. They
   * give their schema, so they write their own settings file
   */
  public static final class TestFlatHolderSettings implements YamlWriteSettingsSupport {

    /** the nested network settings */
    private final TestFlatNestedSettings network = new TestFlatNestedSettings();

    /** the nested zoning settings */
    private final TestFlatSettings zoning = new TestFlatSettings();

    /** @return the nested network settings */
    @NestedSettingsKey(key = "network", level = SettingsKeyLevel.STANDARD,
        description = "The settings file of the nested network settings")
    public TestFlatNestedSettings getNetwork() {
      return network;
    }

    /** @return the nested zoning settings */
    @NestedSettingsKey(key = "zoning", level = SettingsKeyLevel.STANDARD,
        description = "The settings file of the nested zoning settings")
    public TestFlatSettings getZoning() {
      return zoning;
    }

    /** @return the schema of the flat test sources */
    @Override
    public SettingsSchema getSettingsSchema() {
      return FLAT_TEST_SCHEMA;
    }
  }

  /**
   * Flat settings naming the file of nested settings of another header, the value type test settings, as a reader's
   * settings name the settings file of another converter's reader
   */
  public static final class TestFlatHolderOfValueTypeSettings extends TestFlatSettings {

    /** the nested value type settings */
    private final TestValueTypeSettings valueTypes = new TestValueTypeSettings();

    /** @return the nested value type settings */
    @NestedSettingsKey(key = "valueTypes", level = SettingsKeyLevel.STANDARD,
        description = "The settings file of the nested value type settings, of their own header")
    public TestValueTypeSettings getValueTypes() {
      return valueTypes;
    }
  }

  /**
   * Flat settings holding nested settings of another header that fill a section and take a key at their top level, the
   * network settings of the top level test sources, as ActivitySim's reader settings hold a PLANit reader's
   */
  public static final class TestFlatHolderOfSectionSettings extends TestFlatSettings {

    /** the nested network settings, of the top level test sources */
    private final TestTopLevelNetworkSettings network = new TestTopLevelNetworkSettings();

    /** @return the nested network settings */
    @NestedSettingsKey(key = "network", level = SettingsKeyLevel.STANDARD,
        description = "The settings of the nested network, of their own header")
    public TestTopLevelNetworkSettings getNetwork() {
      return network;
    }
  }

  /**
   * Settings filling no section with a key of each type given as one text or made by a converter: a coordinate
   * reference system by its code, a decimal format by its pattern, a separator by its one character, a duration by its
   * value and unit, an area, a location, corrections of locations by id, and periods of the day. They are made with a
   * kind, an enum, when the top level of their sources gives one, and give their schema, so settings naming their file
   * read and write it with that schema, of its own header
   */
  @SettingsHeader(key = "planitValueTypeTestSettings", version = 1)
  public static final class TestValueTypeSettings implements YamlWriteSettingsSupport {

    /** the kind made with, null when made without */
    private final TestKind kind;

    /** locations corrected by id */
    private final Map<String, UserOverride<Coordinate>> locationOverrides = new TreeMap<>();

    /** the periods, end time by start time */
    private final SortedMap<LocalTime, LocalTime> periods = new TreeMap<>();

    /** a coordinate reference system, null when not given */
    private CoordinateReferenceSystem destinationCrs;

    /** a decimal format */
    private DecimalFormat decimalFormat = new DecimalFormat("#.##");

    /** a separator */
    private Character separator = ',';

    /** a duration */
    private DurationWithUnit timePeriodDuration = DurationWithUnit.of(1, Unit.HOUR);

    /** an area, null when not given */
    private Polygon boundingArea;

    /** a location, null when not given */
    private Coordinate location;

    /** Constructor without a kind */
    public TestValueTypeSettings() {
      this.kind = null;
    }

    /** @param kind made with, a value at the top level */
    public TestValueTypeSettings(
        @SettingsTopLevelValue(key = "kind", description = "The kind the settings are made for") TestKind kind) {
      this.kind = kind;
    }

    /** @return the kind made with, null when made without */
    @SettingsRead(key = "kind")
    public TestKind getKind() {
      return kind;
    }

    /** @return the coordinate reference system */
    @SettingsRead(key = "destinationCrs")
    public CoordinateReferenceSystem getDestinationCrs() {
      return destinationCrs;
    }

    /** @param destinationCrs the coordinate reference system */
    @SettingsWrite(key = "destinationCrs", level = SettingsKeyLevel.STANDARD,
        description = "A coordinate reference system, by its code")
    public void setDestinationCrs(CoordinateReferenceSystem destinationCrs) {
      this.destinationCrs = destinationCrs;
    }

    /** @return the decimal format */
    @SettingsRead(key = "decimalFormat")
    public DecimalFormat getDecimalFormat() {
      return decimalFormat;
    }

    /** @param decimalFormat the decimal format */
    @SettingsWrite(key = "decimalFormat", level = SettingsKeyLevel.UNCOMMON,
        description = "A decimal format, by its pattern")
    public void setDecimalFormat(DecimalFormat decimalFormat) {
      this.decimalFormat = decimalFormat;
    }

    /** @return the separator */
    @SettingsRead(key = "separator")
    public Character getSeparator() {
      return separator;
    }

    /** @param separator the separator */
    @SettingsWrite(key = "separator", level = SettingsKeyLevel.UNCOMMON, description = "A separator, one character")
    public void setSeparator(Character separator) {
      this.separator = separator;
    }

    /** @return the duration */
    @SettingsRead(key = "timePeriodDuration")
    public DurationWithUnit getTimePeriodDuration() {
      return timePeriodDuration;
    }

    /** @param timePeriodDuration the duration */
    @SettingsWrite(key = "timePeriodDuration", level = SettingsKeyLevel.STANDARD,
        description = "A duration, by its value and its unit: HOUR, MINUTE, SECOND or MILLISECOND")
    public void setTimePeriodDuration(DurationWithUnit timePeriodDuration) {
      this.timePeriodDuration = timePeriodDuration;
    }

    /** @return the area */
    @SettingsRead(key = "boundingArea")
    public Polygon getBoundingArea() {
      return boundingArea;
    }

    /** @param boundingArea the area */
    @SettingsWrite(key = "boundingArea", level = SettingsKeyLevel.STANDARD,
        description = "An area, as a box or a polygon in degrees")
    public void setBoundingArea(Polygon boundingArea) {
      this.boundingArea = boundingArea;
    }

    /** @return the location */
    @SettingsRead(key = "location")
    public Coordinate getLocation() {
      return location;
    }

    /** @param location the location */
    @SettingsWrite(key = "location", level = SettingsKeyLevel.STANDARD,
        description = "A location, by its latitude and longitude in degrees")
    public void setLocation(Coordinate location) {
      this.location = location;
    }

    /** @return the locations corrected, by id */
    @SettingsRead(key = "locationOverrides")
    public Map<String, UserOverride<Coordinate>> getLocationOverrides() {
      return Collections.unmodifiableMap(locationOverrides);
    }

    /**
     * @param id of the entity whose location is corrected
     * @param location the location, with the reason when there is one
     */
    @SettingsWrite(key = "locationOverrides", effect = SettingsKeyEffect.PUT_EACH, level = SettingsKeyLevel.UNCOMMON,
        description = "Locations corrected, by id")
    public void overrideLocation(String id, UserOverride<Coordinate> location) {
      locationOverrides.put(id, location);
    }

    /** @return the periods, end time by start time */
    @SettingsRead(key = "periods")
    public SortedMap<LocalTime, LocalTime> getPeriods() {
      return Collections.unmodifiableSortedMap(periods);
    }

    /**
     * @param start of the period
     * @param end of the period
     */
    @SettingsWrite(key = "periods", effect = SettingsKeyEffect.PUT_EACH, level = SettingsKeyLevel.STANDARD,
        description = "Periods of the day, each start time with its end time")
    public void addPeriod(LocalTime start, LocalTime end) {
      periods.put(start, end);
    }

    /** @return the schema of the value type test sources */
    @Override
    public SettingsSchema getSettingsSchema() {
      return VALUE_TYPE_TEST_SCHEMA;
    }
  }

  /** The schema of the test sources: the sections test and other */
  protected static final SettingsSchema TEST_SCHEMA = new SettingsSchema(TestSettings.class, TestOtherSettings.class);

  /**
   * The schema of the top level test sources: the sections network, transport and intermodal, ranges made by their
   * converter
   */
  protected static final SettingsSchema TOP_LEVEL_TEST_SCHEMA = new SettingsSchema(List.of(new TestRangeConverter()),
      TestTopLevelNetworkSettings.class, TestTopLevelTransportSettings.class, TestTopLevelIntermodalSettings.class);

  /** The schema of the order test sources: the section first, then the section second */
  protected static final SettingsSchema ORDER_TEST_SCHEMA =
      new SettingsSchema(TestOrderFirstSettings.class, TestOrderSecondSettings.class);

  /** The schema of the flat test sources: settings filling no section, every key at the top level */
  protected static final SettingsSchema FLAT_TEST_SCHEMA = new SettingsSchema(TestFlatSettings.class);

  /** The schema of the value type test sources, durations, polygons and coordinates made by their converters */
  protected static final SettingsSchema VALUE_TYPE_TEST_SCHEMA = new SettingsSchema(List.of(
      new DurationWithUnitSettingsConverter(), new PolygonSettingsConverter(), new CoordinateSettingsConverter()),
      TestValueTypeSettings.class);

  /** The first line of every test source */
  protected static final String HEADER = "planitTestSettings: 1\n";

  /** The first line of every top level test source */
  protected static final String TOP_LEVEL_HEADER = "planitTopLevelTestSettings: 1\n";

  /** The first line of every flat test source */
  protected static final String FLAT_HEADER = "planitFlatTestSettings: 1\n";

  /**
   * Settings made from sources of a schema
   *
   * @param <T> type of the settings
   * @param schema of the sources
   * @param settingsClass to make
   * @param sources in order
   * @return the settings
   */
  protected static <T> T createFromSources(SettingsSchema schema, Class<T> settingsClass, SettingsSource... sources) {
    return new SettingsYamlLoader(schema, List.of(sources)).create(settingsClass);
  }

  /**
   * Settings made from one text under the header of a schema
   *
   * @param <T> type of the settings
   * @param schema of the text
   * @param settingsClass to make
   * @param body the lines after the header
   * @return the settings
   */
  protected static <T> T createFromText(SettingsSchema schema, Class<T> settingsClass, String body) {
    return createFromSources(schema, settingsClass, SettingsSource.ofText(schema, body));
  }

  /** folder for the test files */
  @TempDir
  protected Path tempDir;

  /**
   * A source of a file written in the test folder
   *
   * @param relativePath of the file in the test folder
   * @param text of the file, its header included
   * @return the source
   * @throws IOException when the file cannot be written
   */
  protected SettingsSource writeFile(String relativePath, String text) throws IOException {
    return SettingsSource.ofFile(FileUtils.writeStringCreatingParentDirectories(tempDir.resolve(relativePath), text));
  }

  /**
   * A source of a file written under the test header
   *
   * @param relativePath of the file in the test folder
   * @param body the lines after the header
   * @return the source
   * @throws IOException when the file cannot be written
   */
  protected SettingsSource file(String relativePath, String body) throws IOException {
    return writeFile(relativePath, HEADER + body);
  }

  /**
   * A source of a file written under the flat test header
   *
   * @param relativePath of the file in the test folder
   * @param body the lines after the header
   * @return the source
   * @throws IOException when the file cannot be written
   */
  protected SettingsSource flatFile(String relativePath, String body) throws IOException {
    return writeFile(relativePath, FLAT_HEADER + body);
  }
}
