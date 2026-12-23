package org.goplanit.utils.settings;

import org.goplanit.utils.containers.RawValueUtils;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.exceptions.ProblemsRunTimeException;
import org.goplanit.utils.math.TypeConversionUtil;
import org.goplanit.utils.misc.CollectionUtils;
import org.goplanit.utils.misc.Pair;
import org.goplanit.utils.misc.StringUtils;
import org.goplanit.utils.reflection.ReflectionUtils;
import org.goplanit.utils.settings.annotations.NestedSettingsKey;
import org.goplanit.utils.settings.annotations.SettingsKeyEffect;
import org.goplanit.utils.settings.annotations.SettingsTopLevelValue;
import org.goplanit.utils.settings.annotations.SettingsSection;
import org.goplanit.utils.settings.annotations.SettingsWrite;
import org.goplanit.utils.problem.Problem;
import org.goplanit.utils.problem.Problems;
import org.goplanit.utils.settings.problem.SettingsProblemKind;
import org.goplanit.utils.yaml.SimpleYamlReader;
import org.goplanit.utils.yaml.YamlProblemKind;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Fills settings from YAML settings files and text, by calling the methods of the settings that carry a
 * {@link SettingsWrite} or {@link SettingsSection} annotation
 * <p>
 * For example, settings of a class marked {@code @SettingsHeader(key = "planitExampleSettings", version = 1)} and
 * {@code @SettingsSection(key = "network", ...)}, with the method
 * </p>
 * <pre>
 * &#64;SettingsWrite(key = "trafficSignalKindOverrides", effect = SettingsKeyEffect.PUT_EACH,
 *     level = SettingsKeyLevel.UNCOMMON, description = "Traffic signal kinds by node id")
 * public void overrideTrafficSignalKind(long nodeId, UserOverride&lt;TrafficSignalKind&gt; kind)
 * </pre>
 * <p>
 * made from a file holding
 * </p>
 * <pre>
 * planitExampleSettings: 1
 * network:
 *   trafficSignalKindOverrides:
 *     123: RAMP_METER
 *     456: {value: SIGNAL, reason: "checked on site 2026-10-30"}
 * </pre>
 * <p>
 * by
 * </p>
 * <pre>
 * var settings = new SettingsYamlLoader(new SettingsSchema(ExampleNetworkSettings.class),
 *     List.of(SettingsSource.ofFile(file))).create(ExampleNetworkSettings.class);
 * </pre>
 * <p>
 * get the calls {@code overrideTrafficSignalKind(123, UserOverride.of(RAMP_METER))} and
 * {@code overrideTrafficSignalKind(456, UserOverride.of(SIGNAL, "checked on site 2026-10-30"))}, as if code had made
 * them. Code changing the settings afterwards wins.
 * </p>
 * <p>
 * The loader makes the settings: a value only a constructor can set, such as a country, sits at the top level of the
 * sources, and the constructor taking it ({@link SettingsTopLevelValue}) is called with it, converted to the type it
 * takes, or the constructor taking nothing when no source gives it. The sections are then filled: the settings
 * themselves when their class names a section, otherwise what their getters give, found by the class each gives.
 * Settings made in code are made with their constructors as before.
 * </p>
 * <p>
 * Keys can also sit at the top level of the sources, next to the header, when the settings of several sections share
 * them. They are the keys of the class giving the header, as long as that class fills no section itself. For example,
 * with
 * </p>
 * <pre>
 * &#64;SettingsHeader(key = "planitExampleSettings", version = 1)
 * public abstract class ExampleReaderSettings {
 *   &#64;SettingsWrite(key = "retainTags", level = SettingsKeyLevel.STANDARD, description = "Keep the input tags")
 *   public void setRetainTags(boolean retainTags)
 * }
 *
 * &#64;SettingsSection(key = "network", level = SettingsKeyLevel.STANDARD,
 *     description = "The settings of the network")
 * public class ExampleNetworkSettings extends ExampleReaderSettings
 *
 * &#64;SettingsSection(key = "transport", level = SettingsKeyLevel.STANDARD,
 *     description = "The settings of the transport")
 * public class ExampleTransportSettings extends ExampleReaderSettings
 * </pre>
 * <p>
 * the source
 * </p>
 * <pre>
 * planitExampleSettings: 1
 * retainTags: true
 * network:
 *   maximumSpeed: 80
 * </pre>
 * <p>
 * calls {@code setRetainTags(true)} on the network settings and on the transport settings alike, as both inherit the
 * key, so settings holding both sections get it from one line. Inside {@code network}, {@code retainTags} is no key. A
 * value of a type that is neither one value made from its text nor a small section, such as an area that comes in
 * several forms, is made by the converter of its type registered on the schema ({@link SettingsValueConverter}).
 * </p>
 * <p>
 * Settings filling no section, made from a schema of their one class, take every key of their class at the top level,
 * whichever class in their class chain declares it, so a file holds the settings of one object. A getter marked with
 * {@link NestedSettingsKey} gives nested settings by a key whose value is a file, keys given inline, or a list of
 * both: the nested settings the getter gives are filled from each in the order listed, as stacked sources are, a
 * relative path read against the folder of the file naming it, as they would be filled from that file on their own,
 * inline keys as their section would be, and nested settings the key does not give keep their settings. A section
 * takes the same: a file, its keys inline, or a list of both, a file it names holding the section's keys at its top
 * level after the header, as they would be given inline, so one file can serve every section holding them. Settings
 * filling a section that hold nested settings read with the same schema hand them the keys at their top level
 * ({@link SettingsSchema#getSettingsTakingTopLevelKeysOf(Object)}), so one file can hold every one of their settings.
 * A named file starts with the header of the nested settings: the header of the file naming it, or,
 * when the nested settings give a schema of another header, as another converter's settings do, that schema's, the
 * file then read with that schema, its sections and value converters
 * ({@link SettingsSchema#getSchemaOfNestedSettings(Object)}). A named file that cannot be read, has another header, or
 * names, directly or through others, a file being read is a problem of its own.
 * </p>
 * <p>
 * The loader knows no settings class, so any settings can be filled from files by annotating their methods, and they
 * stay ordinary objects, made and changed in code as before. It finds the method of a key through its annotation, and
 * learns what to turn the text into from the types the method declares, which Java keeps in its signature:
 * {@code long} for the node id, and a {@code UserOverride} holding a {@code TrafficSignalKind} for the value (see
 * {@link ReflectionUtils#getTypeArgument(Type, int)}). Each settings class is looked through once, and its keys kept
 * for every later source.
 * </p>
 * <p>
 * Sources apply in order, each calling methods as code would, so a later source wins for a replacing key and adds to an
 * adding key ({@link SettingsKeyEffect}). A source can name settings files at its top level, beside the header, under
 * {@link SettingsSchema#SETTINGS_FILES_KEY}: they apply before its own keys, in the order listed, as files stacked
 * before it would, each read as a source of its own, so a file can change a few keys of another without the command
 * line stacking them. Within a source the keys apply in the order written, so a later key wins as a
 * later call does in code, with three fixed points: the values at the top level a constructor takes come first; the
 * forms of one list stay together where the first of them is written, the whole list, then its {@code -} form, then its
 * {@code +} form; and sections come after the keys beside them, those at the top level in the order of the schema and
 * nested ones in the order settings are written out in, level first, so the more general settings always apply before
 * the more particular ones below them. Loading is strict: every source is checked, every problem is kept with its
 * source and the path of its key, and all are thrown together once every source is done, so a user fixes every mistake
 * in one go. Reading the YAML is left to {@link SimpleYamlReader}, which gives every value as text and refuses tags, so
 * {@code NO} is never read as false and no Java object is ever made from a file; a source with a YAML problem is not
 * applied, its YAML problems reported with the rest.
 * </p>
 *
 * @author markr
 */
public final class SettingsYamlLoader {

  /** the logger */
  private static final Logger LOGGER = Logger.getLogger(SettingsYamlLoader.class.getCanonicalName());

  /** start of the header key of any format, such as planitOsmConverterSettings */
  private static final String HEADER_KEY_START = "planit";

  /** end of the header key of any format */
  private static final String HEADER_KEY_END = "Settings";

  /** what each kind of value the reader gives is, for problems */
  private static final Map<Class<?>, String> VALUE_DESCRIPTIONS =
      Map.of(String.class, "a single value", List.class, "a list", Map.class, "keys with values");

  /** marks a value that could not be made, its problems recorded already */
  private static final Object FAILED = new Object();

  /**
   * The keys of a section in the order they apply: its settings keys in the order of the source, the forms of one
   * list kept together where the first of them is written, whole list, then minus, then plus; then its nested
   * sections, in the order settings are written out in, level first, whatever the order of the source
   * <p>
   * Applying in the order written lets a later key win, as a later call does in code. Nested sections come last, in
   * the order settings are written out in, so the more general settings of a section always apply before the more
   * particular ones below it: a way type registered for the whole network, for example, before the highway types
   * listed in the highway section
   * </p>
   *
   * @param entries of the section
   * @param index of the settings keys of the settings it fills
   * @return the keys of the entries, in the order they apply
   */
  private static List<String> orderOfApplying(Map<String, Object> entries, SettingsKeyIndex index) {
    var firstPositionOfList = new HashMap<String, Integer>();
    var position = 0;
    for (var key : entries.keySet()) {
      firstPositionOfList.putIfAbsent(SettingsKeyIndex.listKeyOf(key), position++);
    }
    var keys = entries.keySet().stream().filter(key -> index.findSectionGetter(key) == null)
        .sorted(Comparator.comparingInt((String key) -> firstPositionOfList.get(SettingsKeyIndex.listKeyOf(key)))
            .thenComparingInt(SettingsKeyIndex::applyingOrderOfListForm));
    var sections = entries.keySet().stream().filter(key -> index.findSectionGetter(key) != null)
        .sorted(index.inWritingOrder());
    return Stream.concat(keys, sections).collect(Collectors.toList());
  }

  /**
   * Whether a value is an override entry written with its fields, {@code { value: ..., reason: ... }}, the reason
   * being optional
   *
   * @param value to check
   * @return true when it is keys with values, the keys being value, or value and reason
   */
  private static boolean isOverrideWithFields(Object value) {
    if (!(value instanceof Map)) {
      return false;
    }
    var keys = RawValueUtils.asMap(value).keySet();
    return keys.contains(UserOverride.VALUE_FIELD) &&
        Set.of(UserOverride.VALUE_FIELD, UserOverride.REASON_FIELD).containsAll(keys);
  }

  /**
   * The kind of settings problem a YAML problem is: a key given twice is one in any text of keys and values; every
   * other YAML problem makes the text unreadable as settings, the YAML problem's detail saying why
   *
   * @param kind of the YAML problem
   * @return the kind of settings problem
   */
  private static SettingsProblemKind settingsKindOf(YamlProblemKind kind) {
    return kind == YamlProblemKind.DUPLICATE_KEY ? SettingsProblemKind.DUPLICATE_KEY :
        SettingsProblemKind.UNREADABLE_TEXT;
  }

  /** the layout of the sources */
  private final SettingsSchema schema;

  /** each source with a right header, with the values at its top level */
  private final List<Pair<SettingsSource, Map<String, Object>>> parsedSources = new ArrayList<>();

  /** problems found so far, shared with the loaders of nested settings of another schema */
  private final Problems<SettingsProblemKind> problems;

  /** warnings found so far, shared with the loaders of nested settings of another schema */
  private final List<Problem<SettingsProblemKind>> warnings;

  /**
   * the files being read, the source applied first, so a file of nested settings naming one of them back is found;
   * shared with the loaders of nested settings of another schema
   */
  private final Deque<String> filesBeingRead;

  /**
   * Constructor of the loader of nested settings of another schema, sharing the problems, warnings and files being read
   * of the loader of the file naming theirs, so their file is read with their own schema while loading still stops
   * with every problem of every file together
   *
   * @param schema of the nested settings
   * @param namingLoader the loader of the file naming the file of the nested settings
   */
  private SettingsYamlLoader(SettingsSchema schema, SettingsYamlLoader namingLoader) {
    this.schema = schema;
    this.problems = namingLoader.problems;
    this.warnings = namingLoader.warnings;
    this.filesBeingRead = namingLoader.filesBeingRead;
  }

  /**
   * Record a problem
   *
   * @param kind of problem
   * @param source it is in
   * @param keyPath of the key it is about, empty for the source as a whole
   * @param detail what is wrong, for people
   */
  private void addProblem(SettingsProblemKind kind, SettingsSource source, String keyPath, String detail) {
    problems.add(kind, source.getDescription(), keyPath, detail);
  }

  /**
   * The value of a key at the top level of the sources that the constructor of the settings takes, as the type the
   * constructor takes it as, a relative path read against the folder of the source giving it
   *
   * @param index of the keys of the settings
   * @param key at the top level
   * @return the value the last source giving the key as a single value gives, null when none does or when its text does
   *     not convert, which is a problem of that source recorded where it is applied
   */
  private Object findTopLevelValue(SettingsKeyIndex index, String key) {
    String found = null;
    SettingsSource foundIn = null;
    for (var parsed : parsedSources) {
      var text = RawValueUtils.asText(parsed.second().get(key));
      if (text != null) {
        found = text;
        foundIn = parsed.first();
      }
    }
    if (found == null) {
      return null;
    }
    try {
      return TypeConversionUtil.fromString(found, index.findTopLevelValueType(key), foundIn.getBaseFolder());
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  /**
   * Read a source, recording any problem
   *
   * @param source to read
   * @return the values at its top level when its YAML can be read and its header is right, otherwise null
   */
  private Map<String, Object> readTopLevel(SettingsSource source) {
    Object topLevel;
    try {
      topLevel = SimpleYamlReader.read(source.readText());
    } catch (IOException e) {
      addProblem(SettingsProblemKind.FILE_NOT_READ, source, "", "Cannot be read: " + e);
      return null;
    } catch (ProblemsRunTimeException e) {
      e.getProblems(YamlProblemKind.class).forEach(problem ->
          addProblem(settingsKindOf(problem.getKind()), source, problem.getSubject(), problem.getDetail()));
      return null;
    }
    if (!(topLevel instanceof Map)) {
      addProblem(SettingsProblemKind.UNREADABLE_TEXT, source, "", "Holds no keys at its top level");
      return null;
    }
    return isHeaderRight(RawValueUtils.asMap(topLevel), source) ? RawValueUtils.asMap(topLevel) : null;
  }

  /**
   * Read a source and the settings files it names at its top level ({@link SettingsSchema#SETTINGS_FILES_KEY}),
   * recording any problem: each named file is read the same way, so it can name files itself, and is placed before the
   * source naming it, so applying the sources in order applies the named files first and the source's own keys last,
   * as stacked sources are
   *
   * @param source to read
   * @return the sources read with their own keys, without the header and the files named, in the order they apply,
   *     empty when the source cannot be read or its header is wrong
   */
  private List<Pair<SettingsSource, Map<String, Object>>> readWithNamedFiles(SettingsSource source) {
    var topLevel = readTopLevel(source);
    if (topLevel == null) {
      return List.of();
    }
    var ownKeys = new LinkedHashMap<>(topLevel);
    ownKeys.remove(schema.getHeader().key());
    var namedFiles = ownKeys.remove(SettingsSchema.SETTINGS_FILES_KEY);
    var paths = namedFiles == null ? List.of() : convertEntries(
        namedFiles instanceof List ? namedFiles : List.of(namedFiles), Path.class, SettingsSchema.SETTINGS_FILES_KEY,
        source);
    var read = new ArrayList<Pair<SettingsSource, Map<String, Object>>>();
    filesBeingRead.push(source.getDescription());
    for (var path : paths == FAILED ? List.of() : (List<?>) paths) {
      read.addAll(readNamedFile((Path) path, source, SettingsSchema.SETTINGS_FILES_KEY));
    }
    filesBeingRead.pop();
    read.add(Pair.of(source, ownKeys));
    return read;
  }

  /**
   * Read a settings file a source names, as {@link #readWithNamedFiles(SettingsSource)} does, unless it is being read
   * already, which is a loop, recorded as a problem of the source naming it, so files naming each other do not go on
   * without end
   *
   * @param path of the file named
   * @param source naming it
   * @param keyPath of the key naming it
   * @return the file and the files it names, in the order they apply, empty for a loop
   */
  private List<Pair<SettingsSource, Map<String, Object>>> readNamedFile(Path path, SettingsSource source,
      String keyPath) {
    var namedFile = SettingsSource.ofFile(path);
    if (filesBeingRead.contains(namedFile.getDescription())) {
      addProblem(SettingsProblemKind.FILE_REFERENCE_LOOP, source, keyPath,
          String.format("Names %s, which itself names this file, directly or through other files",
              namedFile.getDescription()));
      return List.of();
    }
    return readWithNamedFiles(namedFile);
  }

  /**
   * Check the first key of a source is the header key, with the version
   *
   * @param topLevel values of the source
   * @param source it is
   * @return true when right, otherwise false with the problem recorded
   */
  private boolean isHeaderRight(Map<String, Object> topLevel, SettingsSource source) {
    var header = schema.getHeader();
    var firstKey = topLevel.isEmpty() ? null : topLevel.keySet().iterator().next();
    if (header.key().equals(firstKey)) {
      var version = RawValueUtils.asText(topLevel.get(firstKey));
      if (String.valueOf(header.version()).equals(version)) {
        return true;
      }
      addProblem(SettingsProblemKind.UNKNOWN_VERSION, source, firstKey,
          String.format("Version %s is not known, expected %d", version, header.version()));
    } else if (firstKey != null && firstKey.startsWith(HEADER_KEY_START) && firstKey.endsWith(HEADER_KEY_END)) {
      addProblem(SettingsProblemKind.WRONG_HEADER, source, firstKey,
          String.format("Is for other settings, expected %s", header.key()));
    } else {
      addProblem(SettingsProblemKind.MISSING_HEADER, source, "",
          String.format("The first line is not %s: %d", header.key(), header.version()));
    }
    return false;
  }

  /**
   * Check a value is of the kind expected: a single value, a list, or keys with values
   *
   * @param value as the reader gives it
   * @param kind expected: String, List or Map
   * @param keyPath of the key it is the value of
   * @param source it is in
   * @return true when it is, otherwise false with the problem recorded
   */
  private boolean isKindOf(Object value, Class<?> kind, String keyPath, SettingsSource source) {
    if (kind.isInstance(value)) {
      return true;
    }
    addProblem(SettingsProblemKind.WRONG_TYPE, source, keyPath, "Expected " + VALUE_DESCRIPTIONS.get(kind));
    return false;
  }

  /**
   * Apply the top level of a source, with the source among the files being read while it applies: each key at the top
   * level, in the order of the source, to the settings {@link SettingsSchema#getSettingsTakingTopLevelKeysOf(Object)}
   * gives, a key giving nested settings filling those nested settings; then each section to its settings, in the order
   * of the schema, recording keys outside the schema and sections the settings do not take
   * <p>
   * One method serves the sources given and the files of nested settings alike, so the file of nested settings is read
   * exactly as it would be were the nested settings made on their own. Each source stays among the files being read
   * while it applies, which is how a file of nested settings naming a file further up is found: {@code a.yaml} naming
   * {@code b.yaml}, which names {@code a.yaml} again, for example. A value the constructor takes is read before the
   * settings are made from the sources given; the nested settings are made already when their file is read, so there
   * such a value is only compared with the one they were made with.
   * </p>
   *
   * @param source the top level is of
   * @param topLevel values of the source
   * @param settings to apply it to
   * @param settingsBySectionKey the settings each top level section fills, empty when the settings fill no section
   * @param ofNestedSettings true when the top level is that of the file of nested settings, or keys given inline for
   *     nested settings filling no section or giving a schema of another header, false for a source given
   */
  private void applyTopLevel(SettingsSource source, Map<String, Object> topLevel, Object settings,
      Map<String, Object> settingsBySectionKey, boolean ofNestedSettings) {
    var index = SettingsKeyIndex.of(settings.getClass());
    var topLevelKeySettings = schema.getSettingsTakingTopLevelKeysOf(settings);
    filesBeingRead.push(source.getDescription());
    for (var entry : topLevel.entrySet()) {
      var key = entry.getKey();
      if (key.equals(schema.getHeader().key()) || schema.isSectionKey(key)) {
        continue;
      }
      var nestedSettingsGetter = index.findNestedSettingsGetter(key);
      if (index.getTopLevelValueKeys().contains(key)) {
        if (isKindOf(entry.getValue(), String.class, key, source)) {
          var value = convertText((String) entry.getValue(), index.findTopLevelValueType(key), key, source);
          if (ofNestedSettings && value != FAILED) {
            checkAgainstValueMadeWith(key, value, settings, index, source);
          }
        }
      } else if (nestedSettingsGetter != null && index.isAtTopLevel(nestedSettingsGetter)) {
        applyNestedSettingsKey(nestedSettingsGetter, entry.getValue(), settings, key, source);
      } else {
        applyTopLevelKey(key, entry.getValue(), topLevelKeySettings, source);
      }
    }
    for (var key : schema.getSectionKeys()) {
      if (!topLevel.containsKey(key)) {
        continue;
      }
      if (settingsBySectionKey.containsKey(key)) {
        applySection(topLevel.get(key), settingsBySectionKey.get(key), key, source);
      } else {
        addProblem(SettingsProblemKind.UNKNOWN_KEY, source, key, "A section these settings do not take");
      }
    }
    filesBeingRead.pop();
  }

  /**
   * Compare a value the constructor of nested settings takes, given at the top level of their file, with the value
   * they were made with, as the file naming theirs gave it, recording a problem when the two differ, or when they were
   * made with none
   *
   * @param key of the value
   * @param value as given in the file of the nested settings, converted
   * @param nestedSettings made already
   * @param index of the settings keys of the nested settings
   * @param source the file of the nested settings
   */
  private void checkAgainstValueMadeWith(String key, Object value, Object nestedSettings, SettingsKeyIndex index,
      SettingsSource source) {
    var madeWith = index.readValue(nestedSettings, key);
    if (!value.equals(madeWith)) {
      addProblem(SettingsProblemKind.VALUE_REFUSED, source, key, String.format(
          "Given as %s, while these settings are made with %s, as the file naming this one gives", value,
          madeWith == null ? "none" : madeWith));
    }
  }

  /**
   * One value given for nested settings or a section, as what fills them: the path of a settings file, read against the
   * folder of the source naming it, or keys given inline, a map
   *
   * @param value given
   * @param keyPath of the value, that of the key or of a list entry
   * @param source it is in
   * @return a path, the map, or FAILED with the problem recorded
   */
  private Object convertFileOrInlineKeys(Object value, String keyPath, SettingsSource source) {
    if (value instanceof Map) {
      return value;
    }
    if (!(value instanceof String)) {
      addProblem(SettingsProblemKind.WRONG_TYPE, source, keyPath,
          "Expected the path of a settings file, or keys with values");
      return FAILED;
    }
    return convertText((String) value, Path.class, keyPath, source);
  }

  /**
   * Apply what a key giving nested settings, or a section, gives: the settings file it names, keys given inline, or
   * each of a list of those in the order listed, as stacked sources are, a later entry winning. A list is read as
   * entries, so a problem names the entry, and every entry is checked before any applies, so a mistake in one entry
   * leaves the settings as they were
   * <p>
   * Files and inline keys share one key so a file can give all the settings itself and still name a file where one is
   * shared, or swapped between runs: {@code network: [{highway: {active: true}}, high.yaml]} applies the network keys
   * given inline, then those of {@code high.yaml} over them.
   * </p>
   *
   * @param value of the key: the path of a file, keys with values, or a list of them
   * @param keyPath of the key
   * @param source holding the key
   * @param applyFile applying a file, by its path
   * @param applyInlineKeys applying keys given inline, with the path of their entry
   */
  private void applyFilesOrInlineKeys(Object value, String keyPath, SettingsSource source, Consumer<Path> applyFile,
      BiConsumer<Map<String, Object>, String> applyInlineKeys) {
    var givenValues = value instanceof List ? (List<?>) value : List.of(value);
    var givenPaths = new ArrayList<String>(givenValues.size());
    var converted = new ArrayList<Object>(givenValues.size());
    for (int entryIndex = 0; entryIndex < givenValues.size(); entryIndex++) {
      var entryPath = value instanceof List ? RawValueUtils.appendEntryIndex(keyPath, entryIndex) : keyPath;
      givenPaths.add(entryPath);
      converted.add(convertFileOrInlineKeys(givenValues.get(entryIndex), entryPath, source));
    }
    if (converted.contains(FAILED)) {
      return;
    }
    for (int entryIndex = 0; entryIndex < converted.size(); entryIndex++) {
      var entry = converted.get(entryIndex);
      if (entry instanceof Path) {
        applyFile.accept((Path) entry);
      } else {
        applyInlineKeys.accept(RawValueUtils.asMap(entry), givenPaths.get(entryIndex));
      }
    }
  }

  /**
   * Fill nested settings from what a key giving them gives
   * ({@link #applyFilesOrInlineKeys(Object, String, SettingsSource, Consumer, BiConsumer)})
   *
   * @param getter of the nested settings
   * @param value of the key: the path of a file, keys with values, or a list of them
   * @param settings holding the nested settings
   * @param keyPath of the key
   * @param source holding the key
   */
  private void applyNestedSettingsKey(Method getter, Object value, Object settings, String keyPath,
      SettingsSource source) {
    applyFilesOrInlineKeys(value, keyPath, source,
        path -> fillNestedSettingsFromFile(getter, path, settings, keyPath, source),
        (keys, entryPath) -> fillNestedSettingsFromInlineKeys(getter, keys, settings, entryPath, source));
  }

  /**
   * The nested settings a getter gives, a getter that throws recorded as a problem
   *
   * @param getter of the nested settings
   * @param settings holding them
   * @param keyPath of the key giving them
   * @param source holding the key
   * @return the nested settings, or FAILED with the problem recorded
   * @throws PlanItRunTimeException when the getter gives null, a mistake in the code
   */
  private Object callNestedSettingsGetter(Method getter, Object settings, String keyPath, SettingsSource source) {
    var nestedSettings = call(getter, settings, new Object[0], keyPath, source);
    PlanItRunTimeException.throwIfNull(nestedSettings, "Nested settings %s of %s are null", keyPath,
        settings.getClass().getName());
    return nestedSettings;
  }

  /**
   * The loader of nested settings read with a schema: this one for its own schema, otherwise one of that schema sharing
   * the problems, warnings and files being read of this one
   *
   * @param nestedSchema the nested settings are read with
   * @return the loader
   */
  private SettingsYamlLoader loaderOfSchema(SettingsSchema nestedSchema) {
    return nestedSchema == schema ? this : new SettingsYamlLoader(nestedSchema, this);
  }

  /**
   * Fill nested settings from keys given inline. Nested settings read with this schema that fill a section take the
   * keys of their section, nested sections included, as the settings holding them give the keys at the top level, so a
   * key the section does not hold, a key of the top level among them, is a problem at its path. Other nested settings,
   * those filling no section and those giving a schema of another header, take the keys of a file of their own below
   * its header, its top level and sections, as nothing else gives the keys at their top level
   *
   * @param getter of the nested settings
   * @param keys given inline
   * @param settings holding the nested settings
   * @param keyPath of the keys
   * @param source holding them
   */
  private void fillNestedSettingsFromInlineKeys(Method getter, Map<String, Object> keys, Object settings,
      String keyPath, SettingsSource source) {
    var nestedSettings = callNestedSettingsGetter(getter, settings, keyPath, source);
    if (nestedSettings == FAILED) {
      return;
    }
    var nestedSchema = schema.getSchemaOfNestedSettings(nestedSettings);
    var nestedLoader = loaderOfSchema(nestedSchema);
    if (nestedSchema == schema && nestedSchema.findSectionKeyOf(nestedSettings.getClass()) != null) {
      nestedLoader.applySection(keys, nestedSettings, keyPath, source);
    } else {
      nestedLoader.applyTopLevel(source, keys, nestedSettings, nestedSchema.getSectionSettingsOf(nestedSettings), true);
    }
  }

  /**
   * Fill nested settings from one settings file, as they would be filled from that file on their own: with the schema
   * of the nested settings ({@link SettingsSchema#getSchemaOfNestedSettings(Object)}), so the file starts with its
   * header and is read with its sections and value converters. A file being read already is a loop, recorded and not
   * read again, so files naming each other do not go on without end
   *
   * @param getter of the nested settings
   * @param path of the file
   * @param settings holding the nested settings
   * @param keyPath of the key naming the file
   * @param source naming the file
   */
  private void fillNestedSettingsFromFile(Method getter, Path path, Object settings, String keyPath,
      SettingsSource source) {
    var nestedSettings = callNestedSettingsGetter(getter, settings, keyPath, source);
    if (nestedSettings == FAILED) {
      return;
    }
    var nestedSchema = schema.getSchemaOfNestedSettings(nestedSettings);
    var nestedLoader = loaderOfSchema(nestedSchema);
    for (var read : nestedLoader.readNamedFile(path, source, keyPath)) {
      nestedLoader.applyTopLevel(read.first(), read.second(), nestedSettings,
          nestedSchema.getSectionSettingsOf(nestedSettings), true);
    }
  }

  /**
   * Apply a key at the top level of a source to the settings it applies to, the value converted for each so no two
   * share it, and a value refused recorded once rather than once for each of them
   *
   * @param key at the top level
   * @param value of the key
   * @param topLevelKeySettings the settings the key applies to: those of every section, or the settings themselves when
   *     they fill no section
   * @param source it is in
   */
  private void applyTopLevelKey(String key, Object value, Collection<Object> topLevelKeySettings,
      SettingsSource source) {
    var anySettings = topLevelKeySettings.iterator().next();
    var write = findWrite(SettingsKeyIndex.of(anySettings.getClass()), key, true, key, source);
    if (write == null) {
      addProblem(SettingsProblemKind.UNKNOWN_KEY, source, key, "No such key");
      return;
    }
    var problemCount = problems.size();
    for (var settings : topLevelKeySettings) {
      applyWrite(write, value, settings, key, source);
      if (problems.size() > problemCount) {
        return;
      }
    }
  }

  /**
   * The method writing a key at the top level or in a section, found by its name or by a former name, which is warned
   * about
   *
   * @param index of the settings keys of the settings
   * @param key as given in the source
   * @param atTopLevel true for a key at the top level of the source, false for one in a section
   * @param keyPath of the key
   * @param source it is in
   * @return the method, null when the settings have no such key there
   */
  private Method findWrite(SettingsKeyIndex index, String key, boolean atTopLevel, String keyPath,
      SettingsSource source) {
    var write = index.findWrite(key);
    var former = write == null ? index.findFormerWrite(key) : null;
    var found = write != null ? write : former;
    if (found == null || index.isAtTopLevel(found) != atTopLevel) {
      return null;
    }
    if (former != null) {
      var warning = new Problem<>(SettingsProblemKind.FORMER_KEY_USED, source.getDescription(), keyPath,
          "Applied under its current name " + former.getAnnotation(SettingsWrite.class).key());
      warnings.add(warning);
      LOGGER.warning(warning.toString());
    }
    return found;
  }

  /**
   * Apply a section to its settings: its keys given inline, the settings file it names, or each of a list of those in
   * the order listed ({@link #applyFilesOrInlineKeys(Object, String, SettingsSource, Consumer, BiConsumer)})
   * <p>
   * A file a section names holds the section's keys at its top level, as they would be given inline, so one file can
   * serve every section holding those keys, such as the mode mappings of two writers.
   * </p>
   *
   * @param value of the section
   * @param settings it fills
   * @param path of the section
   * @param source it is in
   */
  private void applySection(Object value, Object settings, String path, SettingsSource source) {
    applyFilesOrInlineKeys(value, path, source,
        file -> readNamedFile(file, source, path).forEach(
            read -> applySectionKeys(read.second(), settings, path, read.first())),
        (keys, entryPath) -> applySectionKeys(keys, settings, entryPath, source));
  }

  /**
   * Apply the keys of a section to its settings, in the order of {@link #orderOfApplying(Map, SettingsKeyIndex)}, with
   * their source among the files being read while they apply, as
   * {@link #applyTopLevel(SettingsSource, Map, Object, Map, boolean)} does
   *
   * @param entries the keys of the section with their values
   * @param settings it fills
   * @param path of the section
   * @param source they are in
   */
  private void applySectionKeys(Map<String, Object> entries, Object settings, String path, SettingsSource source) {
    var index = SettingsKeyIndex.of(settings.getClass());
    checkAddedAndRemoved(entries, path, source);
    filesBeingRead.push(source.getDescription());
    orderOfApplying(entries, index).forEach(key -> applyEntry(key, entries.get(key), settings, index, path, source));
    filesBeingRead.pop();
  }

  /**
   * Record values a section both adds, under a key ending in {@code +}, and removes, under the same key ending in
   * {@code -}
   *
   * @param entries of the section
   * @param path of the section
   * @param source it is in
   */
  private void checkAddedAndRemoved(Map<String, Object> entries, String path, SettingsSource source) {
    for (var entry : entries.entrySet()) {
      var key = entry.getKey();
      var removed = key.endsWith(SettingsKeyIndex.ADD_SUFFIX) ?
          entries.get(SettingsKeyIndex.listKeyOf(key) + SettingsKeyIndex.REMOVE_SUFFIX) : null;
      if (!(removed instanceof List) || !(entry.getValue() instanceof List)) {
        continue;
      }
      var both = ((List<?>) entry.getValue()).stream().map(RawValueUtils::asText)
          .collect(Collectors.toCollection(LinkedHashSet::new));
      both.retainAll(((List<?>) removed).stream().map(RawValueUtils::asText).collect(Collectors.toSet()));
      both.remove(null);
      if (!both.isEmpty()) {
        addProblem(SettingsProblemKind.ADDED_AND_REMOVED, source, RawValueUtils.appendKey(path, key),
            String.format("%s both added and removed", both));
      }
    }
  }

  /**
   * Apply one key of a section: a section of its own, a key giving nested settings, or a key written through its
   * method
   *
   * @param key as given in the source
   * @param value of the key
   * @param settings the section fills
   * @param index of the settings keys of the settings
   * @param path of the section
   * @param source it is in
   */
  private void applyEntry(String key, Object value, Object settings, SettingsKeyIndex index, String path,
      SettingsSource source) {
    var keyPath = RawValueUtils.appendKey(path, key);
    var sectionGetter = index.findSectionGetter(key);
    if (sectionGetter != null) {
      var section = call(sectionGetter, settings, new Object[0], keyPath, source);
      PlanItRunTimeException.throwIfNull(section, "Section %s of %s is null", key, settings.getClass().getName());
      if (section != FAILED) {
        applySection(value, section, keyPath, source);
      }
      return;
    }
    var nestedSettingsGetter = index.findNestedSettingsGetter(key);
    if (nestedSettingsGetter != null && !index.isAtTopLevel(nestedSettingsGetter)) {
      applyNestedSettingsKey(nestedSettingsGetter, value, settings, keyPath, source);
      return;
    }
    var write = findWrite(index, key, false, keyPath, source);
    if (write == null) {
      addProblem(SettingsProblemKind.UNKNOWN_KEY, source, keyPath,
          index.findWrite(key) != null ? "A key of the top level, not of this section" : "No such key");
      return;
    }
    applyWrite(write, value, settings, keyPath, source);
  }

  /**
   * Apply a key through its method, by the effect its annotation gives
   *
   * @param method writing the key
   * @param value of the key
   * @param settings to call the method on
   * @param keyPath of the key
   * @param source it is in
   */
  private void applyWrite(Method method, Object value, Object settings, String keyPath, SettingsSource source) {
    var types = method.getGenericParameterTypes();
    var effect = method.getAnnotation(SettingsWrite.class).effect();
    switch (effect) {
    case REPLACE:
      call(method, settings, new Object[] {convert(value, types[0], keyPath, source)}, keyPath, source);
      break;
    case ADD_EACH:
    case REMOVE_EACH:
      var entries = convertEntries(value, types[0], keyPath, source);
      if (entries != FAILED) {
        var list = (List<?>) entries;
        for (int entryIndex = 0; entryIndex < list.size(); entryIndex++) {
          call(method, settings, new Object[] {list.get(entryIndex)},
              RawValueUtils.appendEntryIndex(keyPath, entryIndex), source);
        }
      }
      break;
    case PUT_EACH:
      var map = convertMap(value, types[0], types[1], keyPath, source);
      if (map != FAILED) {
        ((Map<?, ?>) map).forEach((key, entryValue) -> call(method, settings, new Object[] {key, entryValue},
            RawValueUtils.appendKey(keyPath, String.valueOf(key)), source));
      }
      break;
    default:
      throw new PlanItRunTimeException("Settings key effect %s is not known", effect);
    }
  }

  /**
   * A value as a type a method declares, made by the converter of the type when the schema has one
   *
   * @param value as the reader gives it
   * @param type declared, which can have type arguments
   * @param keyPath of the key
   * @param source it is in
   * @return the value, or FAILED with its problems recorded
   */
  private Object convert(Object value, Type type, String keyPath, SettingsSource source) {
    var rawClass = ReflectionUtils.getRawClass(type);
    var converter = schema.findConverter(rawClass);
    if (converter != null) {
      try {
        return converter.fromRawValue(value);
      } catch (IllegalArgumentException e) {
        addProblem(SettingsProblemKind.VALUE_REFUSED, source, keyPath, e.getMessage());
        return FAILED;
      }
    }
    if (rawClass == UserOverride.class) {
      return convertOverride(value, ReflectionUtils.getTypeArgument(type, 0), keyPath, source);
    }
    if (rawClass.isArray()) {
      var entries = convertEntries(value, rawClass.getComponentType(), keyPath, source);
      return entries == FAILED ? FAILED : CollectionUtils.toArray((List<?>) entries, rawClass.getComponentType());
    }
    if (Collection.class.isAssignableFrom(rawClass)) {
      var entries = convertEntries(value, ReflectionUtils.getTypeArgument(type, 0), keyPath, source);
      return entries == FAILED ? FAILED : CollectionUtils.toCollectionAssignableTo((List<?>) entries, rawClass);
    }
    if (Map.class.isAssignableFrom(rawClass)) {
      return convertMap(value, ReflectionUtils.getTypeArgument(type, 0), ReflectionUtils.getTypeArgument(type, 1),
          keyPath, source);
    }
    if (value instanceof Map) {
      return convertSection(value, rawClass, keyPath, source);
    }
    if (!isKindOf(value, String.class, keyPath, source)) {
      return FAILED;
    }
    return convertText((String) value, rawClass, keyPath, source);
  }

  /**
   * The value of an override entry, written plainly or as {@code { value: ..., reason: ... }}
   *
   * @param value of the entry
   * @param valueType of the value the override holds
   * @param keyPath of the key
   * @param source it is in
   * @return the override, or FAILED with its problems recorded
   */
  private Object convertOverride(Object value, Type valueType, String keyPath, SettingsSource source) {
    if (!isOverrideWithFields(value)) {
      var overrideValue = convert(value, valueType, keyPath, source);
      return overrideValue == FAILED ? FAILED : UserOverride.of(overrideValue);
    }
    var fields = RawValueUtils.asMap(value);
    var reason = fields.get(UserOverride.REASON_FIELD);
    if (reason != null &&
        !isKindOf(reason, String.class, RawValueUtils.appendKey(keyPath, UserOverride.REASON_FIELD), source)) {
      return FAILED;
    }
    var overrideValue = convert(fields.get(UserOverride.VALUE_FIELD), valueType,
        RawValueUtils.appendKey(keyPath, UserOverride.VALUE_FIELD), source);
    return overrideValue == FAILED ? FAILED : UserOverride.of(overrideValue, RawValueUtils.asText(reason));
  }

  /**
   * The entries of a list, each as a type
   *
   * @param value of the list
   * @param entryType of each entry
   * @param keyPath of the key
   * @param source it is in
   * @return the entries in order, as a List, or FAILED with the problems recorded
   */
  private Object convertEntries(Object value, Type entryType, String keyPath, SettingsSource source) {
    if (!isKindOf(value, List.class, keyPath, source)) {
      return FAILED;
    }
    var list = (List<?>) value;
    var entries = new ArrayList<Object>(list.size());
    for (int entryIndex = 0; entryIndex < list.size(); entryIndex++) {
      entries.add(convert(list.get(entryIndex), entryType, RawValueUtils.appendEntryIndex(keyPath, entryIndex),
          source));
    }
    return entries.stream().anyMatch(entry -> entry == FAILED) ? FAILED : entries;
  }

  /**
   * The entries of a map, each key and value as a type
   *
   * @param value of the map
   * @param keyType of each key
   * @param valueType of each value
   * @param keyPath of the key the map is the value of
   * @param source it is in
   * @return the map in the order of the source, or FAILED with the problems recorded
   */
  private Object convertMap(Object value, Type keyType, Type valueType, String keyPath, SettingsSource source) {
    if (!isKindOf(value, Map.class, keyPath, source)) {
      return FAILED;
    }
    var map = new LinkedHashMap<Object, Object>();
    var failed = false;
    for (var entry : RawValueUtils.asMap(value).entrySet()) {
      var entryPath = RawValueUtils.appendKey(keyPath, entry.getKey());
      var key = convertText(entry.getKey(), ReflectionUtils.getRawClass(keyType), entryPath, source);
      var entryValue = convert(entry.getValue(), valueType, entryPath, source);
      failed |= key == FAILED || entryValue == FAILED;
      map.put(key, entryValue);
    }
    return failed ? FAILED : map;
  }

  /**
   * A small section given as a value: settings of a class with keys of its own, made with its constructor without
   * arguments, so keys left out keep its defaults
   *
   * @param value of the section
   * @param sectionClass the value is of
   * @param keyPath of the key
   * @param source it is in
   * @return the filled section, or FAILED with its problems recorded
   */
  private Object convertSection(Object value, Class<?> sectionClass, String keyPath, SettingsSource source) {
    if (!SettingsKeyIndex.of(sectionClass).hasKeys()) {
      addProblem(SettingsProblemKind.WRONG_TYPE, source, keyPath, "Expected a single value");
      return FAILED;
    }
    var section = ReflectionUtils.createInstance(sectionClass.getName());
    var problemCount = problems.size();
    applySection(value, section, keyPath, source);
    return problems.size() > problemCount ? FAILED : section;
  }

  /**
   * A text as a type, a name that is no constant of an enum type being an unknown enum value and any other text that
   * does not fit a value of the wrong type
   *
   * @param text to convert
   * @param type to convert to
   * @param keyPath of the key
   * @param source it is in, whose folder relative paths are read against
   * @return the value, or FAILED with the problem recorded
   */
  private Object convertText(String text, Class<?> type, String keyPath, SettingsSource source) {
    try {
      return TypeConversionUtil.fromString(text, type, source.getBaseFolder());
    } catch (IllegalArgumentException e) {
      if (type.isEnum()) {
        addProblem(SettingsProblemKind.UNKNOWN_ENUM_VALUE, source, keyPath,
            String.format("'%s' is not one of %s", text, StringUtils.toStrings(type.getEnumConstants())));
      } else {
        addProblem(SettingsProblemKind.WRONG_TYPE, source, keyPath,
            String.format("'%s' is not a valid %s", text, type.getSimpleName()));
      }
      return FAILED;
    }
  }

  /**
   * Call a method of the settings, recording a value it refuses with an {@code IllegalArgumentException}
   *
   * @param method to call
   * @param settings to call it on
   * @param arguments to call it with; when any is FAILED the method is not called
   * @param keyPath of the key
   * @param source it is in
   * @return what the method returns, or FAILED when not called or refused
   * @throws PlanItRunTimeException when the method cannot be called or fails in any other way
   */
  private Object call(Method method, Object settings, Object[] arguments, String keyPath, SettingsSource source) {
    if (Arrays.stream(arguments).anyMatch(argument -> argument == FAILED)) {
      return FAILED;
    }
    try {
      return method.invoke(settings, arguments);
    } catch (InvocationTargetException e) {
      if (e.getCause() instanceof IllegalArgumentException) {
        addProblem(SettingsProblemKind.VALUE_REFUSED, source, keyPath, e.getCause().getMessage());
        return FAILED;
      }
      throw new PlanItRunTimeException("Settings key %s failed in %s", e.getCause(), keyPath, method);
    } catch (IllegalAccessException e) {
      throw new PlanItRunTimeException("Settings key %s cannot call %s", e, keyPath, method);
    }
  }

  /**
   * Constructor, reading every source, so a problem with reading one is reported when the sources are applied
   *
   * @param schema the layout of the sources
   * @param sources in the order they apply, a later one winning for a replacing key
   */
  public SettingsYamlLoader(SettingsSchema schema, List<SettingsSource> sources) {
    this.schema = schema;
    this.problems = new Problems<>();
    this.warnings = new ArrayList<>();
    this.filesBeingRead = new ArrayDeque<>();
    for (var source : sources) {
      parsedSources.addAll(readWithNamedFiles(source));
    }
  }

  /**
   * Make settings of a class from the sources: made with the values at the top level its constructor takes, then filled
   * by every source in order. Call it once
   *
   * @param <T> type of the settings
   * @param settingsClass to make: the class of a section of the schema, or one giving such settings through getters
   * @return the settings
   * @throws ProblemsRunTimeException holding every problem found, of the kinds of {@link SettingsProblemKind}, when
   *     there is any
   */
  public <T> T create(Class<T> settingsClass) {
    var index = SettingsKeyIndex.of(settingsClass);
    var settings = settingsClass.cast(index.createSettings(key -> findTopLevelValue(index, key)));
    var settingsBySectionKey = schema.getSectionSettingsOf(settings);
    parsedSources.forEach(
        parsed -> applyTopLevel(parsed.first(), parsed.second(), settings, settingsBySectionKey, false));
    problems.throwIfAny("Settings files have");
    return settings;
  }

  /**
   * Warnings found while applying, such as a key given by a former name, which do not stop the sources from applying
   *
   * @return the warnings, in the order found
   */
  public List<Problem<SettingsProblemKind>> getWarnings() {
    return Collections.unmodifiableList(warnings);
  }
}
