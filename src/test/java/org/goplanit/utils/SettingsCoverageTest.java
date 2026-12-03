package org.goplanit.utils;

import org.goplanit.utils.settings.SettingsCoverage;
import org.goplanit.utils.settings.SettingsSchema;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.SettingsYamlLoader;
import org.goplanit.utils.settings.annotations.CoveredBySettingsKey;
import org.goplanit.utils.settings.annotations.DelegatedToSyncedInternalSettingsKeys;
import org.goplanit.utils.settings.annotations.MarksGetterOfNestedSettings;
import org.goplanit.utils.settings.annotations.MarksMethodChangingSettings;
import org.goplanit.utils.settings.annotations.NestedSettingsKey;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsHeader;
import org.goplanit.utils.settings.annotations.SettingsRead;
import org.goplanit.utils.settings.annotations.SettingsSection;
import org.goplanit.utils.settings.annotations.SettingsWrite;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of {@link SettingsCoverage}: settings whose annotations cover them have nothing reported, and each kind of gap
 * is reported by the method or key it is found on
 *
 * @author markr
 */
public class SettingsCoverageTest {

  /** Settings whose annotations cover them: a key with its read, and a convenience covered by that key */
  public static final class TestCoveredSettings {

    /** a name */
    private String name;

    /** @return the name */
    @SettingsRead(key = "name")
    public String getName() {
      return name;
    }

    /** @param name the name */
    @SettingsWrite(key = "name", level = SettingsKeyLevel.STANDARD, description = "A name")
    public void setName(String name) {
      this.name = name;
    }

    /** @param name the name, in capitals */
    @CoveredBySettingsKey("name")
    public void setNameInCapitals(String name) {
      setName(name.toUpperCase());
    }
  }

  /**
   * Settings with one gap of each kind: a setter without a marker, a getter of nested settings without one, a key
   * without a read, and a convenience covered by a key there is not
   */
  public static final class TestUncoveredSettings {

    /** the nested settings */
    private final TestCoveredSettings nested = new TestCoveredSettings();

    /** a number */
    private int number;

    /** @return the nested settings */
    public TestCoveredSettings getNested() {
      return nested;
    }

    /** @param number the number */
    public void setUnmarked(int number) {
      this.number = number;
    }

    /** @param number the number, written but not read */
    @SettingsWrite(key = "number", level = SettingsKeyLevel.STANDARD, description = "A number")
    public void setNumber(int number) {
      this.number = number;
    }

    /** @param text the number, as text */
    @CoveredBySettingsKey("none")
    public void setNumberFromText(String text) {
      setNumber(Integer.parseInt(text));
    }
  }

  /** Nested settings, held internally, with an output folder and no country */
  public static final class TestNestedSettings {

    /** a folder */
    private String outputDirectory;

    /** @return the folder */
    @SettingsRead(key = "outputDirectory")
    public String getOutputDirectory() {
      return outputDirectory;
    }

    /** @param outputDirectory the folder */
    @SettingsWrite(key = "outputDirectory", level = SettingsKeyLevel.STANDARD, description = "A folder")
    public void setOutputDirectory(String outputDirectory) {
      this.outputDirectory = outputDirectory;
    }
  }

  /**
   * Settings holding settings internally, made from the file a key names, setting their output folder, which they
   * take, and their country, which they do not
   */
  public static final class TestHolderSettings {

    /** the settings held */
    private final TestNestedSettings nested = new TestNestedSettings();

    /** @return the settings held */
    @NestedSettingsKey(key = "nested", level = SettingsKeyLevel.STANDARD,
        description = "The file of the nested settings")
    public TestNestedSettings getNested() {
      return nested;
    }

    /** @param outputDirectory the folder of the settings held */
    @DelegatedToSyncedInternalSettingsKeys("outputDirectory")
    public void setOutputDirectory(String outputDirectory) {
      nested.setOutputDirectory(outputDirectory);
    }

    /** @param country ignored, the settings held having none */
    @DelegatedToSyncedInternalSettingsKeys("country")
    public void setCountry(String country) {
      /* nothing to set */
    }
  }

  /** A base of settings holding settings internally, declaring the method setting their output folder */
  public abstract static class TestHolderBaseSettings {

    /** @return the settings held, which the class extending this one holds */
    protected abstract TestNestedSettings getHeld();

    /** @param outputDirectory the folder of the settings held */
    @DelegatedToSyncedInternalSettingsKeys("outputDirectory")
    public void setOutputDirectory(String outputDirectory) {
      getHeld().setOutputDirectory(outputDirectory);
    }
  }

  /** Settings holding settings internally, made from the file a key names, their folder set by the base's method */
  public static final class TestHolderExtendingBaseSettings extends TestHolderBaseSettings {

    /** the settings held */
    private final TestNestedSettings nested = new TestNestedSettings();

    /** {@inheritDoc} */
    @Override
    protected TestNestedSettings getHeld() {
      return nested;
    }

    /** @return the settings held */
    @NestedSettingsKey(key = "nested", level = SettingsKeyLevel.STANDARD,
        description = "The file of the nested settings")
    public TestNestedSettings getNested() {
      return nested;
    }
  }

  /** Settings marking a method as delegated to settings held internally, while holding none */
  public static final class TestHolderOfNothingSettings {

    /** @param outputDirectory ignored */
    @DelegatedToSyncedInternalSettingsKeys("outputDirectory")
    public void setOutputDirectory(String outputDirectory) {
      /* nothing to set */
    }
  }

  /** What test settings with a count do, declared by an interface that is not settings */
  public interface TestCounting {

    /** Count again from zero */
    public abstract void restartCounting();
  }

  /**
   * Settings whose methods are told apart without lists of names: a key and a section marked with annotations known by
   * their mark alone, a method of an interface that is not settings, a copy, a fluent setter named with any verb, and a
   * logging method of their own, the last two needing a mark like any other method changing settings
   */
  public static final class TestUnlistedSettings implements TestCounting {

    /** the nested settings */
    private final TestCoveredSettings details = new TestCoveredSettings();

    /** a scale */
    private double scale;

    /** a count */
    private int count;

    /** @return the nested settings */
    @TestSection
    public TestCoveredSettings getDetails() {
      return details;
    }

    /**
     * @param name of the nested settings
     * @return the nested settings of that name, these being the only ones, null for any other name
     */
    public TestCoveredSettings getDetailsNamed(String name) {
      return name.equals(details.getName()) ? details : null;
    }

    /** @param count the count */
    @TestKey
    public void setCount(int count) {
      this.count = count;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void restartCounting() {
      count = 0;
    }

    /**
     * @param scale the scale
     * @return these settings
     */
    public TestUnlistedSettings applyScale(double scale) {
      this.scale = scale;
      return this;
    }

    /** Log the scale and the count */
    public void logScaleAndCount() {
      /* nothing to log in a test */
    }

    /** @return a copy of these settings, holding the same nested settings */
    public TestUnlistedSettings shallowClone() {
      var copy = new TestUnlistedSettings();
      copy.scale = scale;
      copy.count = count;
      return copy;
    }
  }

  /**
   * The keys of test settings in a class of their own, a key naming the file of nested settings among them, with their
   * reset and their logging and nothing else
   */
  public static class TestYamlKeyedSettings {

    /** a scale */
    private double scale;

    /** the settings held, made from the file a key names */
    private final TestNestedSettings nested = new TestNestedSettings();

    /** @param scale the scale */
    @SettingsWrite(key = "scale", level = SettingsKeyLevel.STANDARD, description = "A scale")
    public void setScale(double scale) {
      this.scale = scale;
    }

    /** @return the scale */
    @SettingsRead(key = "scale")
    public double getScale() {
      return scale;
    }

    /** @return the settings held */
    @NestedSettingsKey(key = "nested", level = SettingsKeyLevel.STANDARD,
        description = "The file of the nested settings")
    public TestNestedSettings getNested() {
      return nested;
    }

    /** Put the scale back to its default */
    public void reset() {
      scale = 0;
    }

    /** @param level to log at */
    public void logSettings(int level) {
      /* nothing to log in a test */
    }
  }

  /** Settings extending their YAML keyed class directly, adding only what code uses */
  public static final class TestSettingsOfYamlKeyedClass extends TestYamlKeyedSettings {

    /** @return whether the scale enlarges, for code */
    public boolean isEnlarging() {
      return getScale() > 1;
    }
  }

  /** A YAML keyed class holding, besides its key, a method for code that belongs on its settings class */
  public static class TestBrokenYamlKeyedSettings {

    /** a count */
    private int count;

    /** @param count the count */
    @SettingsWrite(key = "count", level = SettingsKeyLevel.STANDARD, description = "A count")
    public void setCount(int count) {
      this.count = count;
    }

    /** @return the count */
    @SettingsRead(key = "count")
    public int getCount() {
      return count;
    }

    /** @return whether there is a count, for code */
    public boolean isCounting() {
      return count > 0;
    }
  }

  /** Settings declaring a key of their own and overriding a key of their YAML keyed class */
  public static final class TestBrokenSettingsOfYamlKeyedClass extends TestBrokenYamlKeyedSettings {

    /** a size */
    private int size;

    /** @param size the size */
    @SettingsWrite(key = "size", level = SettingsKeyLevel.STANDARD, description = "A size")
    public void setSize(int size) {
      this.size = size;
    }

    /** @return the size */
    public int getSize() {
      return size;
    }

    /** {@inheritDoc} */
    @Override
    public void setCount(int count) {
      super.setCount(count);
    }
  }

  /** The class giving the header of test settings made from settings files, filling no section itself */
  @SettingsHeader(key = "planitTestFileSettings", version = 1)
  public abstract static class TestFileSettings {
  }

  /** Settings of a nested section, which code makes only through the settings holding them */
  public static final class TestNestedSectionSettings {

    /** a speed */
    private double speed;

    /** @return the speed */
    @SettingsRead(key = "speed")
    public double getSpeed() {
      return speed;
    }

    /** @param speed the speed */
    @SettingsWrite(key = "speed", level = SettingsKeyLevel.STANDARD, description = "A speed")
    public void setSpeed(double speed) {
      this.speed = speed;
    }
  }

  /** Settings filling a section, made from settings files through their own class, holding a nested section */
  @SettingsSection(key = "network", level = SettingsKeyLevel.STANDARD, description = "The network")
  public static final class TestNetworkFileSettings extends TestFileSettings {

    /** the settings of the nested section */
    private final TestNestedSectionSettings nested = new TestNestedSectionSettings();

    /**
     * Settings made from settings files
     *
     * @param sources in the order they apply
     * @return the settings
     */
    public static TestNetworkFileSettings createFromYaml(List<SettingsSource> sources) {
      return new SettingsYamlLoader(FILE_SCHEMA, sources).create(TestNetworkFileSettings.class);
    }

    /** @return the settings of the nested section */
    @SettingsSection(key = "nested", level = SettingsKeyLevel.STANDARD, description = "The nested section")
    public TestNestedSectionSettings getNested() {
      return nested;
    }
  }

  /** Settings filling a section, without a static method making them from settings files */
  @SettingsSection(key = "zoning", level = SettingsKeyLevel.STANDARD, description = "The zoning")
  public static final class TestZoningFileSettings extends TestFileSettings {
  }

  /** Settings filling a section whose static method making them from settings files returns the header class */
  @SettingsSection(key = "services", level = SettingsKeyLevel.STANDARD, description = "The services")
  public static final class TestServicesFileSettings extends TestFileSettings {

    /**
     * Settings made from settings files, as the header class
     *
     * @param sources in the order they apply
     * @return the settings
     */
    public static TestFileSettings createFromYaml(List<SettingsSource> sources) {
      return new SettingsYamlLoader(FILE_SCHEMA, sources).create(TestServicesFileSettings.class);
    }
  }

  /** An abstract class marked with the section its subclass fills */
  @SettingsSection(key = "demands", level = SettingsKeyLevel.STANDARD, description = "The demands")
  public abstract static class TestDemandsFileBaseSettings extends TestFileSettings {
  }

  /** Settings filling the section of the abstract class they extend, made from settings files through their class */
  public static final class TestDemandsFileSettings extends TestDemandsFileBaseSettings {

    /**
     * Settings made from settings files
     *
     * @param sources in the order they apply
     * @return the settings
     */
    public static TestDemandsFileSettings createFromYaml(List<SettingsSource> sources) {
      return new SettingsYamlLoader(FILE_SCHEMA, sources).create(TestDemandsFileSettings.class);
    }
  }

  /** A key annotation of the tests' own, known to the checks by its mark alone */
  @MarksMethodChangingSettings
  @Retention(RetentionPolicy.RUNTIME)
  @Target(ElementType.METHOD)
  public @interface TestKey {
  }

  /** A section annotation of the tests' own, known to the checks by its mark alone */
  @MarksGetterOfNestedSettings
  @Retention(RetentionPolicy.RUNTIME)
  @Target(ElementType.METHOD)
  public @interface TestSection {
  }

  /** the schema of the test settings made from settings files */
  private static final SettingsSchema FILE_SCHEMA = new SettingsSchema(TestNetworkFileSettings.class,
      TestZoningFileSettings.class, TestServicesFileSettings.class, TestDemandsFileBaseSettings.class);

  /**
   * The annotation types declared in the package of a class, read from the folder of its compiled classes, as the tests
   * run them
   *
   * @param member a class of the package
   * @return the annotation types, in no particular order
   * @throws IOException when the folder cannot be listed
   * @throws URISyntaxException never, the folder being found by the class loader
   */
  private static List<Class<?>> findAnnotationTypesInPackageOf(Class<?> member) throws IOException, URISyntaxException {
    var packageName = member.getPackageName();
    var folder = Path.of(member.getClassLoader().getResource(packageName.replace('.', '/')).toURI());
    try (var files = Files.list(folder)) {
      return files.map(file -> file.getFileName().toString())
          .filter(name -> name.endsWith(".class") && !name.contains("$"))
          .map(name -> loadClass(packageName + "." + name.substring(0, name.length() - ".class".length())))
          .filter(Class::isAnnotation).collect(Collectors.toList());
    }
  }

  /**
   * A class by its name, as the class loader of the tests has it
   *
   * @param className in full
   * @return the class
   */
  private static Class<?> loadClass(String className) {
    try {
      return Class.forName(className);
    } catch (ClassNotFoundException e) {
      throw new IllegalStateException(className, e);
    }
  }

  /**
   * Verify whether an annotation type can be written on methods: its target includes methods, or it has no target,
   * which allows any declaration
   *
   * @param annotationType to check
   * @return true when it can
   */
  private static boolean isWrittenOnMethods(Class<?> annotationType) {
    var target = annotationType.getAnnotation(Target.class);
    return target == null || Arrays.asList(target.value()).contains(ElementType.METHOD);
  }

  /** Settings whose annotations cover them have nothing reported */
  @Test
  public void coveredSettingsHaveNothingReported() {
    var coverage = SettingsCoverage.of(TestCoveredSettings.class);
    assertEquals(List.of(), coverage.findUnmarkedMethodsChangingSettings());
    assertEquals(List.of(), coverage.findUnmarkedGettersOfNestedSettings());
    assertEquals(List.of(), coverage.findKeysWithoutRead());
    assertEquals(List.of(), coverage.findUnknownCoveringKeys());
  }

  /** Each kind of gap is reported once, by the method or key it is found on */
  @Test
  public void eachGapReported() {
    var coverage = SettingsCoverage.of(TestUncoveredSettings.class);
    assertEquals(List.of("TestUncoveredSettings#setUnmarked(int)"), coverage.findUnmarkedMethodsChangingSettings());
    assertEquals(List.of("TestUncoveredSettings#getNested()"), coverage.findUnmarkedGettersOfNestedSettings());
    assertEquals(List.of("TestUncoveredSettings: number"), coverage.findKeysWithoutRead());
    assertEquals(List.of("TestUncoveredSettings#setNumberFromText(String)"), coverage.findUnknownCoveringKeys());
  }

  /**
   * A getter naming the file of settings held internally marks that getter, and a method delegated to their keys is
   * covered when every one of them takes the key; a key they do not take, or holding no such settings, is reported
   */
  @Test
  public void delegatedToSettingsHeldInternally() {
    var coverage = SettingsCoverage.of(TestHolderSettings.class, TestHolderOfNothingSettings.class);
    assertEquals(List.of(), coverage.findUnmarkedMethodsChangingSettings());
    assertEquals(List.of(), coverage.findUnmarkedGettersOfNestedSettings());
    assertEquals(
        List.of("TestHolderOfNothingSettings#setOutputDirectory(String)", "TestHolderSettings#setCountry(String)"),
        coverage.findUnknownCoveringKeys());
  }

  /**
   * A method delegated to the keys of settings held internally, declared on a base that holds none, is covered when
   * the class checked, which extends the base, holds settings that take the key
   */
  @Test
  public void delegatedMethodOfABaseCheckedOnTheClassExtendingIt() {
    var coverage = SettingsCoverage.of(TestHolderExtendingBaseSettings.class);
    assertEquals(List.of(), coverage.findUnmarkedMethodsChangingSettings());
    assertEquals(List.of(), coverage.findUnknownCoveringKeys());
  }

  /**
   * Methods are told apart without lists of names: annotations count by their mark, a method of an interface that is
   * not settings is no key, a getter looking up nested settings by an argument changes nothing, a copy returning its
   * own class is no getter of nested settings, and a fluent setter named with any verb and a logging method of the
   * settings' own are reported until marked
   */
  @Test
  public void methodsToldApartWithoutListsOfNames() {
    var coverage = SettingsCoverage.of(TestUnlistedSettings.class);
    assertEquals(List.of("TestUnlistedSettings#applyScale(double)", "TestUnlistedSettings#logScaleAndCount()"),
        coverage.findUnmarkedMethodsChangingSettings());
    assertEquals(List.of(), coverage.findUnmarkedGettersOfNestedSettings());
  }

  /**
   * Settings whose keys sit in a YAML keyed class keep them apart: a settings class extends its YAML keyed class
   * directly, declares no key or section, and overrides none of its class's, and the YAML keyed class declares only
   * keys and sections, its reset and its logSettings(int). A split kept so has nothing reported; each break is
   * reported by the class or method breaking it
   */
  @Test
  public void yamlKeyedSplitBreaksReported() {
    var kept = Map.<Class<?>, Class<?>>of(TestSettingsOfYamlKeyedClass.class, TestYamlKeyedSettings.class);
    assertEquals(List.of(), SettingsCoverage.findSettingsClassesNotExtendingTheirYamlKeyedClassDirectly(kept));
    assertEquals(List.of(), SettingsCoverage.findKeysAndSectionsDeclaredOnSettingsClasses(kept));
    assertEquals(List.of(), SettingsCoverage.findKeysAndSectionsOverriddenBySettingsClasses(kept));
    assertEquals(List.of(), SettingsCoverage.findMethodsOfYamlKeyedClassesNotKeysOrSections(kept));

    var broken = Map.<Class<?>, Class<?>>of(TestBrokenSettingsOfYamlKeyedClass.class,
        TestBrokenYamlKeyedSettings.class, TestHolderOfNothingSettings.class, TestYamlKeyedSettings.class);
    assertEquals(List.of("TestHolderOfNothingSettings"),
        SettingsCoverage.findSettingsClassesNotExtendingTheirYamlKeyedClassDirectly(broken));
    assertEquals(List.of("TestBrokenSettingsOfYamlKeyedClass#setSize(int)"),
        SettingsCoverage.findKeysAndSectionsDeclaredOnSettingsClasses(broken));
    assertEquals(List.of("TestBrokenSettingsOfYamlKeyedClass#setCount(int)"),
        SettingsCoverage.findKeysAndSectionsOverriddenBySettingsClasses(broken));
    assertEquals(List.of("TestBrokenYamlKeyedSettings#isCounting()"),
        SettingsCoverage.findMethodsOfYamlKeyedClassesNotKeysOrSections(broken));
  }

  /**
   * The four checks of the YAML keyed split run together: a split kept so has nothing reported, and each break is
   * reported once, in the order of the checks, by the class or method breaking it
   */
  @Test
  public void yamlKeyedSplitProblemsFoundTogether() {
    var kept = Map.<Class<?>, Class<?>>of(TestSettingsOfYamlKeyedClass.class, TestYamlKeyedSettings.class);
    assertEquals(List.of(), SettingsCoverage.findYamlKeyedSplitProblems(kept));

    var broken = Map.<Class<?>, Class<?>>of(TestBrokenSettingsOfYamlKeyedClass.class,
        TestBrokenYamlKeyedSettings.class, TestHolderOfNothingSettings.class, TestYamlKeyedSettings.class);
    var problems = SettingsCoverage.findYamlKeyedSplitProblems(broken);
    assertEquals(4, problems.size());
    assertTrue(problems.get(0).endsWith("TestHolderOfNothingSettings"));
    assertTrue(problems.get(1).endsWith("TestBrokenSettingsOfYamlKeyedClass#setSize(int)"));
    assertTrue(problems.get(2).endsWith("TestBrokenSettingsOfYamlKeyedClass#setCount(int)"));
    assertTrue(problems.get(3).endsWith("TestBrokenYamlKeyedSettings#isCounting()"));
  }

  /**
   * Every settings class filling a section of the schema has a public static createFromYaml returning its own class: a
   * class without it, or whose method returns the header class, is reported, while the settings of a nested section
   * and an abstract class marked with the section its subclass fills are left out
   */
  @Test
  public void settingsClassesWithoutCreateFromYamlReported() {
    var coverage = SettingsCoverage.of(TestNetworkFileSettings.class, TestZoningFileSettings.class,
        TestServicesFileSettings.class, TestDemandsFileBaseSettings.class, TestDemandsFileSettings.class);
    assertEquals(List.of("TestServicesFileSettings", "TestZoningFileSettings"),
        coverage.findSettingsClassesWithoutCreateFromYaml(FILE_SCHEMA));
  }

  /**
   * Every annotation of the settings annotations package that can be written on methods carries the mark of what it
   * says, {@link MarksMethodChangingSettings} or {@link MarksGetterOfNestedSettings}, as the checks know annotations by
   * those marks alone: an annotation added there without a mark fails this test by its name, so whoever adds it decides
   * which mark it carries. Annotations of classes or parameters, and the marks themselves, are left out by their target
   *
   * @throws IOException when the package's classes cannot be listed
   * @throws URISyntaxException never, the package being found by the class loader
   */
  @Test
  public void everySettingsAnnotationOfMethodsCarriesAMark() throws IOException, URISyntaxException {
    var unmarked = findAnnotationTypesInPackageOf(SettingsWrite.class).stream()
        .filter(annotationType -> isWrittenOnMethods(annotationType) &&
            !annotationType.isAnnotationPresent(MarksMethodChangingSettings.class) &&
            !annotationType.isAnnotationPresent(MarksGetterOfNestedSettings.class))
        .map(Class::getSimpleName).sorted().collect(Collectors.toList());
    assertEquals(List.of(), unmarked);
  }
}
