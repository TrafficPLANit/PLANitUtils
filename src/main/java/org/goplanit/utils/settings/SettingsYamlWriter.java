package org.goplanit.utils.settings;

import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.math.TypeConversionUtil;
import org.goplanit.utils.misc.CollectionUtils;
import org.goplanit.utils.misc.FileUtils;
import org.goplanit.utils.misc.StringUtils;
import org.goplanit.utils.reflection.ReflectionUtils;
import org.goplanit.utils.settings.annotations.NestedSettingsKey;
import org.goplanit.utils.settings.annotations.SettingsKeyEffect;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsRead;
import org.goplanit.utils.settings.annotations.SettingsSection;
import org.goplanit.utils.settings.annotations.SettingsWrite;
import org.goplanit.utils.yaml.SimpleYamlWriter;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Writes settings out as YAML text in the format {@link SettingsYamlLoader} reads, through the getters of the settings
 * marked with {@link SettingsRead}, the reverse of loading
 * <p>
 * For example, settings of a class marked {@code @SettingsHeader(key = "planitExampleSettings", version = 1)} and
 * {@code @SettingsSection(key = "network", ...)}, whose key {@code maximumSpeed} was changed to 80 in code, written
 * with
 * </p>
 * <pre>
 * new SettingsYamlWriter(new SettingsSchema(ExampleNetworkSettings.class), settings,
 *     SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, true, false, Path.of("network.yaml")).write();
 * </pre>
 * <p>
 * give the file
 * </p>
 * <pre>
 * # The kind of these settings and the version of their keys
 * planitExampleSettings: 1
 * network:
 *   # The settings of the network
 *   # --- standard ---
 *   # Highest speed on any road, in km/h
 *   maximumSpeed: 80
 * </pre>
 * <p>
 * It exists so that anyone can see every key of some settings with its value and description, start a file from them,
 * or keep the choices made in a run, and read them back into equal settings. A writer holds the text of the one file
 * it is made for, made when it is constructed. A file holds the header, then the values at the top level the
 * constructor of the settings took and the keys at the top level, both read from the settings themselves when they fill
 * no section, otherwise from the settings of the first section, which settings holding the settings of the sections
 * pass their values at the top level on to, then the sections in the order of the schema.
 * The keys at the top level, and the keys and nested sections inside a section, go by level, then by the class first
 * annotating their method, the keys of a class before those of the classes extending it, then by name: the order nested
 * sections apply in when read.
 * With descriptions, each level has a heading, each section starts with its description, and each key has its
 * description above it, with what it does when it is not a plain replace and the values of an enum it takes; without,
 * the file holds no comment at all. A key is written through its getter, whole: a list in place of its {@code +} and
 * {@code -} forms, the entries of an adding key, and the map of a putting key. Values are written as
 * {@link TypeConversionUtil#toString(Object)} gives them, an override with a reason as
 * {@code {value: ..., reason: ...}}, a small section as its keys that have a value, and a type with a converter as the
 * converter gives it. Of every key, one with no value is commented out when descriptions are written, so taking the
 * {@code #} away puts it where it belongs, and left out otherwise. Of the keys differing from defaults, each key is
 * compared with that of fresh settings made with the same values at the top level. A section with no key to write is
 * left out. A key without a getter is a mistake in the code, so it throws.
 * </p>
 * <p>
 * With descriptions, the defaults can be given in them too: a key replacing one value, whose value differs from that
 * of fresh settings made with the same values at the top level, has {@code Default:} and that value, on one line, as
 * the last line of its description, such as {@code # Default: 80} above {@code maximumSpeed: 100}. A key adding,
 * removing or putting entries, a list or a map, a key whose default has no value, and a key at its default get none.
 * </p>
 * <p>
 * With descriptions, the header line has a comment above it saying it gives the kind of the settings and the version of
 * their keys. Settings filling no section have every key of their class at the top level. Settings filling a section
 * whose nested settings, read with the same schema, share every value at the top level
 * ({@link SettingsSchema#getNestedSettingsTakingTopLevelKeysOf(Object)}) are written as one file: those keys once at
 * the top level, read from the first of them, and under each key giving nested settings ({@link NestedSettingsKey})
 * their section's keys, as in a file of their own, nested settings with no key to write left out. Otherwise such a key
 * is always written, as the name of a file of their own: the name of the file written without its extension, then
 * {@code _}, the key and {@code .yaml}, such as {@code zoning: intermodal_zoning.yaml} in {@code intermodal.yaml}.
 * {@link #write()} writes that file next to the file naming it, so the files read back give the same settings, and
 * settings with nested settings written into one folder keep their own files, while {@link #toString()} gives the
 * text of the naming file only. One file is written only when every nested settings shares those values, so no value
 * of one of them is lost.
 * </p>
 * <p>
 * Written as one file ({@code oneFile}), as the full defaults files shipped with each converter are, no key names a
 * file: every nested settings is written under its key with its keys inline, so the file read back gives the same
 * settings. Nested settings of another header, or filling no section, are written as the keys of a file of their own
 * without the header, such as {@code network:} followed by {@code inputSource} and the other keys of a PLANit network
 * reader in a file of ActivitySim settings, as the loader reads them. Nested settings filling a section of the schema
 * they are read with take the keys at the top level of the file holding them, so they are written inline only when
 * they share every value at the top level, as above; when they do not, one file cannot hold them, and the writer throws
 * rather than lose a value.
 * </p>
 * <p>
 * With descriptions, a key with former names, still read with a warning, gives them in its description, such as
 * {@code # Former names: maximumReachInMeters}, so a file using one can be matched to the key.
 * </p>
 *
 * @author markr
 */
public final class SettingsYamlWriter {

  /** what the comment above a key adds for an effect other than a plain replace; the {@code -} forms are not written */
  private static final Map<SettingsKeyEffect, String> EFFECT_NOTES = Map.of(
      SettingsKeyEffect.ADD_EACH, " (adds to the list)",
      SettingsKeyEffect.PUT_EACH, " (adds or replaces by key)");

  /** what the comment above the header line says, written with the descriptions */
  private static final String HEADER_DESCRIPTION = "The kind of these settings and the version of their keys";

  /** what joins the name of a file and the key naming the file of its nested settings, in the name of that file */
  private static final String NESTED_SETTINGS_FILE_NAME_SEPARATOR = "_";

  /** the extension of the file nested settings are written to, after the key naming it */
  private static final String NESTED_SETTINGS_FILE_EXTENSION = ".yaml";

  /**
   * The heading of a level, such as "--- standard ---"
   *
   * @param level to head
   * @return the heading
   */
  private static String headingOf(SettingsKeyLevel level) {
    return "--- " + level.name().toLowerCase() + " ---";
  }

  /**
   * The enum a value of a type is or holds, through overrides, collections, arrays and the values of maps; the keys of
   * maps are left out, as a file need not list what an id can be
   *
   * @param type declared, which can have type arguments
   * @return the enum, null when there is none
   */
  private static Class<?> findEnumOf(Type type) {
    var rawClass = ReflectionUtils.getRawClass(type);
    if (rawClass.isEnum()) {
      return rawClass;
    }
    if (rawClass.isArray()) {
      return findEnumOf(rawClass.getComponentType());
    }
    if (rawClass == UserOverride.class || Collection.class.isAssignableFrom(rawClass)) {
      return findEnumOf(ReflectionUtils.getTypeArgument(type, 0));
    }
    if (Map.class.isAssignableFrom(rawClass)) {
      return findEnumOf(ReflectionUtils.getTypeArgument(type, 1));
    }
    return null;
  }

  /**
   * The lines describing a key: its description, with what it does when it is not a plain replace, the values of an
   * enum it takes, its former names, and its default when one is given
   *
   * @param write the method writing the key
   * @param defaultText the text of the key's default, null to give none
   * @return the lines
   */
  private static List<String> describeYamlKey(Method write, String defaultText) {
    var annotation = write.getAnnotation(SettingsWrite.class);
    var lines = new ArrayList<String>();
    lines.add(annotation.description() + EFFECT_NOTES.getOrDefault(annotation.effect(), ""));
    /* the value is the last parameter: the only one, or the value of a putting key's entry, after its key */
    var types = write.getGenericParameterTypes();
    var enumClass = findEnumOf(types[types.length - 1]);
    if (enumClass != null) {
      lines.add("Values: " + String.join(", ", StringUtils.toStrings(enumClass.getEnumConstants())));
    }
    if (annotation.formerKeys().length > 0) {
      lines.add("Former names: " + String.join(", ", annotation.formerKeys()));
    }
    if (defaultText != null) {
      lines.add("Default: " + defaultText);
    }
    return lines;
  }

  /**
   * Verify whether a key replaces one value: its method takes the whole value, which is neither a list, a map nor an
   * array, such as a number, a text, an enum value or a small section
   *
   * @param write the method writing the key
   * @return true when it does
   */
  private static boolean replacesOneValue(Method write) {
    var valueType = write.getParameterTypes()[write.getParameterCount() - 1];
    return write.getAnnotation(SettingsWrite.class).effect() == SettingsKeyEffect.REPLACE &&
        !Collection.class.isAssignableFrom(valueType) && !Map.class.isAssignableFrom(valueType) &&
        !valueType.isArray();
  }

  /**
   * The text of a value at the top level that the constructor of the settings took
   *
   * @param settings of the first section, holding the value, as the settings made with it pass it on to them
   * @param index of the keys of the settings of the first section
   * @param key of the value
   * @return the text, null when there is no value
   * @throws PlanItRunTimeException when the value has no getter
   */
  private static String readTopLevelValueText(Object settings, SettingsKeyIndex index, String key) {
    var value = index.readValue(settings, key);
    return value == null ? null : TypeConversionUtil.toString(value);
  }

  /**
   * The settings of a nested section, or nested settings, through their getter
   *
   * @param sectionGetter of the nested section or nested settings
   * @param settings holding them, null for none, as when there are no defaults to compare with
   * @return the settings of the nested section or the nested settings, null when there are no settings to read
   */
  private static Object readNestedSectionOf(Method sectionGetter, Object settings) {
    return settings == null ? null : ReflectionUtils.invoke(sectionGetter, settings);
  }

  /**
   * The raw value of a value of a converter's type
   *
   * @param <T> type converted
   * @param converter of the type
   * @param value of the type
   * @return the raw value the converter gives
   */
  private static <T> Object toRawValueOf(SettingsValueConverter<T> converter, Object value) {
    return converter.toRawValue(converter.getValueType().cast(value));
  }

  /** the layout of the text */
  private final SettingsSchema schema;

  /** which keys to write */
  private final SettingsFileContentType content;

  /** true to write the descriptions and level headings as comments, and keys with no value commented out */
  private final boolean withDescriptions;

  /**
   * true to give, in the description of each key replacing one value whose value differs from its default, that
   * default; only with the descriptions
   */
  private final boolean withDefaultsInDescriptions;

  /** the file the text is written to, which the files of the nested settings are named after */
  private final Path file;

  /**
   * true to write the settings as one file, every nested settings under its key rather than in a file of its own
   */
  private final boolean oneFile;

  /** the YAML written so far, shared with the writers of nested settings written inline */
  private final SimpleYamlWriter yaml;

  /** the writer of the file of each of the nested settings a key names, in the order of the keys */
  private final List<SettingsYamlWriter> nestedSettingsWriters = new ArrayList<>();

  /**
   * true when the nested settings the keys giving nested settings give are written inline, in this one file, false
   * when each is written to a file of its own that the key names
   */
  private final boolean nestedSettingsWrittenInline;

  /**
   * The raw value of a value of a type the method of a key takes, from which the loader makes an equal value
   *
   * @param value to write, not null
   * @param type declared by the method, which can have type arguments
   * @return text, a list, or a map
   */
  private Object toRawValue(Object value, Type type) {
    var rawClass = ReflectionUtils.getRawClass(type);
    var converter = schema.findConverter(rawClass);
    if (converter != null) {
      return toRawValueOf(converter, value);
    }
    if (value instanceof UserOverride) {
      return toRawOverride((UserOverride<?>) value, ReflectionUtils.getTypeArgument(type, 0));
    }
    if (rawClass.isArray()) {
      return toRawValues(CollectionUtils.toList(value), rawClass.getComponentType());
    }
    if (value instanceof Collection) {
      return toRawValues((Collection<?>) value, ReflectionUtils.getTypeArgument(type, 0));
    }
    if (value instanceof Map) {
      return toRawMap((Map<?, ?>) value, ReflectionUtils.getTypeArgument(type, 1));
    }
    if (SettingsKeyIndex.of(value.getClass()).hasKeys()) {
      return toRawSection(value);
    }
    return TypeConversionUtil.toString(value);
  }

  /**
   * The raw value of an override: that of its value, or {@code {value: ..., reason: ...}} when it has a reason
   *
   * @param override to write
   * @param valueType declared for its value
   * @return the raw value
   */
  private Object toRawOverride(UserOverride<?> override, Type valueType) {
    var rawValue = toRawValue(override.getValue(), valueType);
    if (!override.hasReason()) {
      return rawValue;
    }
    var fields = new LinkedHashMap<String, Object>();
    fields.put(UserOverride.VALUE_FIELD, rawValue);
    fields.put(UserOverride.REASON_FIELD, override.getReason());
    return fields;
  }

  /**
   * The raw values of values of one type, in order
   *
   * @param values to write
   * @param entryType declared for each value
   * @return the raw values
   */
  private List<Object> toRawValues(Collection<?> values, Type entryType) {
    return values.stream().map(value -> toRawValue(value, entryType)).collect(Collectors.toList());
  }

  /**
   * The raw value of a map, each key as text
   *
   * @param map to write
   * @param valueType declared for each value
   * @return the raw value, keys with values in the order of the map
   */
  private Map<String, Object> toRawMap(Map<?, ?> map, Type valueType) {
    var rawMap = new LinkedHashMap<String, Object>();
    map.forEach((key, value) -> rawMap.put(TypeConversionUtil.toString(key), toRawValue(value, valueType)));
    return rawMap;
  }

  /**
   * The raw value of a small section, the value of a key: its keys that have a value, in writing order
   *
   * @param section to write
   * @return the keys with their raw values
   */
  private Map<String, Object> toRawSection(Object section) {
    var index = SettingsKeyIndex.of(section.getClass());
    var fields = new LinkedHashMap<String, Object>();
    for (var key : index.getSectionEntryKeysInWritingOrder()) {
      var sectionGetter = index.findSectionGetter(key);
      var rawValue = sectionGetter != null ? toRawSection(readNestedSectionOf(sectionGetter, section)) :
          toRawValueOfKey(section, index, key);
      if (rawValue != null) {
        fields.put(key, rawValue);
      }
    }
    return fields;
  }

  /**
   * The raw value of a key of settings, read whole through its getter: the value of a replacing key, the entries of
   * an adding key, the values of a map by id being its entries, and the map of a putting key
   *
   * @param settings to read
   * @param index of the keys of the settings
   * @param key to write
   * @return the raw value, null when the key has no value
   * @throws PlanItRunTimeException when the key has no getter
   */
  private Object toRawValueOfKey(Object settings, SettingsKeyIndex index, String key) {
    var value = index.readValue(settings, key);
    if (value == null) {
      return null;
    }
    var write = index.findWrite(key);
    var types = write.getGenericParameterTypes();
    switch (write.getAnnotation(SettingsWrite.class).effect()) {
    case ADD_EACH:
      var entries = value instanceof Map ? ((Map<?, ?>) value).values() : CollectionUtils.toList(value);
      return toRawValues(entries, types[0]);
    case PUT_EACH:
      return toRawMap((Map<?, ?>) value, types[1]);
    default:
      return toRawValue(value, types[0]);
    }
  }

  /**
   * Verify whether every key is written, rather than only those differing from the defaults: when the content asks
   * for every key, or when there are no defaults to compare with
   *
   * @param defaults fresh settings of the same class, null when there are none
   * @return true when every key is written
   */
  private boolean isEveryKeyWritten(Object defaults) {
    return content == SettingsFileContentType.ALL_KEYS || defaults == null;
  }

  /**
   * The text of a key's default for its description: the value of fresh settings, as the key's value would be written,
   * on one line, when the defaults are given in the descriptions, the key replaces one value, its default has a value,
   * and its value differs from the default
   *
   * @param settings holding the key
   * @param defaults fresh settings of the same class, null when there are none
   * @param index of the keys of the settings
   * @param key to describe
   * @return the text, null when the description gives no default
   */
  private String findDefaultTextToDescribe(Object settings, Object defaults, SettingsKeyIndex index, String key) {
    if (!withDescriptions || !withDefaultsInDescriptions || defaults == null ||
        !replacesOneValue(index.findWrite(key))) {
      return null;
    }
    var defaultRawValue = toRawValueOfKey(defaults, index, key);
    if (defaultRawValue == null || defaultRawValue.equals(toRawValueOfKey(settings, index, key))) {
      return null;
    }
    return SimpleYamlWriter.toOneLineString(defaultRawValue);
  }

  /**
   * Verify whether a key or nested section of settings is written. Of every key, a key is written when it has a
   * value, or when descriptions are written, to be commented out; of the keys differing from defaults, when its value
   * differs from theirs. A nested section is written when it has a key to write. A key giving nested settings is
   * always written, as the name of their file, and, with the nested settings written inline, when they have a key to
   * write
   *
   * @param settings holding the key or nested section
   * @param defaults fresh settings of the same class to compare with, null when there are none, so every key is written
   * @param index of the keys of the settings
   * @param key of the key or nested section
   * @return true when it is written, false otherwise
   */
  private boolean isWritten(Object settings, Object defaults, SettingsKeyIndex index, String key) {
    var nestedSettingsGetter = index.findNestedSettingsGetter(key);
    if (nestedSettingsGetter != null) {
      if (nestedSettingsWrittenInline) {
        return hasKeysToWrite(readNestedSectionOf(nestedSettingsGetter, settings),
            readNestedSectionOf(nestedSettingsGetter, defaults));
      }
      return !oneFile || hasOwnFileKeysToWrite(readNestedSectionOf(nestedSettingsGetter, settings));
    }
    var sectionGetter = index.findSectionGetter(key);
    if (sectionGetter != null) {
      return hasKeysToWrite(readNestedSectionOf(sectionGetter, settings), readNestedSectionOf(sectionGetter, defaults));
    }
    var rawValue = toRawValueOfKey(settings, index, key);
    if (isEveryKeyWritten(defaults)) {
      return rawValue != null || withDescriptions;
    }
    return rawValue != null && !rawValue.equals(toRawValueOfKey(defaults, index, key));
  }

  /**
   * Verify whether the settings of a section have a key to write: of their own, a key giving nested settings, or one
   * in a nested section
   *
   * @param settings of the section
   * @param defaults fresh settings of the same class to compare with, null to write every key
   * @return true when a key is written, false when the section has nothing to write
   */
  private boolean hasKeysToWrite(Object settings, Object defaults) {
    var index = SettingsKeyIndex.of(settings.getClass());
    return index.getSectionEntryKeysInWritingOrder().stream()
        .anyMatch(key -> isWritten(settings, defaults, index, key));
  }

  /**
   * Verify whether settings share every value at their top level, as written: the values their constructors took and
   * their keys at the top level
   *
   * @param settingsToCompare of classes sharing the class giving the header, so taking the same keys at the top level
   * @return true when every one of them gives the same values as the first
   */
  private boolean shareTopLevelValues(List<Object> settingsToCompare) {
    var first = settingsToCompare.get(0);
    var firstIndex = SettingsKeyIndex.of(first.getClass());
    for (var other : settingsToCompare.subList(1, settingsToCompare.size())) {
      var otherIndex = SettingsKeyIndex.of(other.getClass());
      for (var key : firstIndex.getTopLevelValueKeys()) {
        if (!otherIndex.getTopLevelValueKeys().contains(key) || !Objects.equals(
            readTopLevelValueText(first, firstIndex, key), readTopLevelValueText(other, otherIndex, key))) {
          return false;
        }
      }
      for (var key : firstIndex.getTopLevelKeysInWritingOrder()) {
        if (firstIndex.findWrite(key) != null && (otherIndex.findWrite(key) == null || !Objects.equals(
            toRawValueOfKey(first, firstIndex, key), toRawValueOfKey(other, otherIndex, key)))) {
          return false;
        }
      }
    }
    return true;
  }

  /**
   * Verify whether nested settings, written as a file of their own, would hold more than their header: a value or a
   * key, or a commented out key with the descriptions
   *
   * @param nestedSettings to verify
   * @return true when they would, false when their file would hold the header only
   */
  private boolean hasOwnFileKeysToWrite(Object nestedSettings) {
    var ownFile = new SettingsYamlWriter(schema.getSchemaOfNestedSettings(nestedSettings), nestedSettings, content,
        false, false, file, true, new SimpleYamlWriter(), false);
    return !ownFile.toString().isEmpty();
  }

  /**
   * Add a key giving nested settings with their keys inline: under the key, with its description, the keys of the
   * nested settings as a file of their own would hold them, read with their schema
   * ({@link SettingsSchema#getSchemaOfNestedSettings(Object)}), without the header, as the loader reads keys given
   * inline for nested settings filling no section or giving a schema of another header
   *
   * @param key giving the nested settings
   * @param nestedSettingsGetter of the nested settings
   * @param settings holding the nested settings
   * @throws IllegalStateException when the nested settings are read with this schema and fill a section of it, as they
   *     then take the keys at the top level of the file holding them, which do not hold their values
   */
  private void addNestedSettingsInline(String key, Method nestedSettingsGetter, Object settings) {
    var nestedSettings = ReflectionUtils.invoke(nestedSettingsGetter, settings);
    var nestedSchema = schema.getSchemaOfNestedSettings(nestedSettings);
    if (nestedSchema == schema && nestedSchema.findSectionKeyOf(nestedSettings.getClass()) != null) {
      throw new IllegalStateException(String.format("Settings of %s cannot be written as one file: their nested "
          + "settings %s fill a section, and differ from the others at the top level", settings.getClass().getName(),
          key));
    }
    yaml.startSection(key);
    if (withDescriptions) {
      yaml.addComment(nestedSettingsGetter.getAnnotation(NestedSettingsKey.class).description());
    }
    new SettingsYamlWriter(nestedSchema, nestedSettings, content, withDescriptions, withDefaultsInDescriptions, file,
        true, yaml, false);
    yaml.endSection();
  }

  /**
   * Add a key, with the lines describing it above it when descriptions are written
   *
   * @param key to add
   * @param descriptionLines of the key
   * @param rawValue of the key, null to add it commented out
   */
  private void addKey(String key, List<String> descriptionLines, Object rawValue) {
    if (withDescriptions) {
      descriptionLines.forEach(yaml::addComment);
    }
    if (rawValue == null) {
      yaml.addCommentedOutKey(key);
    } else {
      yaml.addEntry(key, rawValue);
    }
  }

  /**
   * Add a section, starting with its description when descriptions are written, then its keys and nested sections
   *
   * @param key of the section
   * @param description of the section
   * @param settings of the section
   * @param defaults fresh settings of the same class to compare with, null to write every key
   */
  private void addSection(String key, String description, Object settings, Object defaults) {
    yaml.startSection(key);
    if (withDescriptions) {
      yaml.addComment(description);
    }
    addKeys(settings, defaults, false);
    yaml.endSection();
  }

  /**
   * Add a key naming the settings file of nested settings, the file next to the file written, named after it followed
   * by the key, keeping a writer of the nested settings to write that file with their schema
   * ({@link SettingsSchema#getSchemaOfNestedSettings(Object)}), so it starts with their header
   *
   * @param key naming the file
   * @param nestedSettingsGetter of the nested settings
   * @param settings holding the nested settings
   */
  private void addNestedSettingsFile(String key, Method nestedSettingsGetter, Object settings) {
    var nestedSettingsFile = file.resolveSibling(FileUtils.getFileNameWithoutExtension(file.getFileName().toString())
        + NESTED_SETTINGS_FILE_NAME_SEPARATOR + key + NESTED_SETTINGS_FILE_EXTENSION);
    addKey(key, List.of(nestedSettingsGetter.getAnnotation(NestedSettingsKey.class).description()),
        nestedSettingsFile.getFileName().toString());
    var nestedSettings = ReflectionUtils.invoke(nestedSettingsGetter, settings);
    nestedSettingsWriters.add(new SettingsYamlWriter(schema.getSchemaOfNestedSettings(nestedSettings), nestedSettings,
        content, withDescriptions, withDefaultsInDescriptions, nestedSettingsFile));
  }

  /**
   * Add the keys of settings that are written: their keys at the top level, or the keys and nested sections of a
   * section, in writing order, under a heading per level when descriptions are written. A key giving nested settings
   * names their file, or, with the nested settings written inline, holds their section's keys, or, written as one
   * file, the keys of their own file
   *
   * @param settings to add the keys of
   * @param defaults fresh settings of the same class to compare with, null to write every key
   * @param atTopLevel true for the keys at the top level, false for those of a section
   */
  private void addKeys(Object settings, Object defaults, boolean atTopLevel) {
    var index = SettingsKeyIndex.of(settings.getClass());
    SettingsKeyLevel headedLevel = null;
    for (var key : atTopLevel ? index.getTopLevelKeysInWritingOrder() : index.getSectionEntryKeysInWritingOrder()) {
      if (!isWritten(settings, defaults, index, key)) {
        continue;
      }
      if (withDescriptions && index.getLevel(key) != headedLevel) {
        headedLevel = index.getLevel(key);
        yaml.addComment(headingOf(headedLevel));
      }
      var nestedSettingsGetter = index.findNestedSettingsGetter(key);
      var sectionGetter = index.findSectionGetter(key);
      if (nestedSettingsGetter != null && nestedSettingsWrittenInline) {
        addSection(key, nestedSettingsGetter.getAnnotation(NestedSettingsKey.class).description(),
            readNestedSectionOf(nestedSettingsGetter, settings), readNestedSectionOf(nestedSettingsGetter, defaults));
      } else if (nestedSettingsGetter != null && oneFile) {
        addNestedSettingsInline(key, nestedSettingsGetter, settings);
      } else if (nestedSettingsGetter != null) {
        addNestedSettingsFile(key, nestedSettingsGetter, settings);
      } else if (sectionGetter == null) {
        addKey(key, describeYamlKey(index.findWrite(key), findDefaultTextToDescribe(settings, defaults, index, key)),
            toRawValueOfKey(settings, index, key));
      } else {
        addSection(key, sectionGetter.getAnnotation(SettingsSection.class).description(),
            readNestedSectionOf(sectionGetter, settings), readNestedSectionOf(sectionGetter, defaults));
      }
    }
  }

  /**
   * Constructor, writing the YAML text of settings
   * <p>
   * The text is made here, once, so {@link #toString()} and {@link #write()} give the same text however often they
   * are called: the header, the values and keys at the top level, then the sections, as the class javadoc describes,
   * with fresh settings made with the same values at the top level when the keys differing from the defaults are
   * written or the defaults are given in the descriptions.
   * </p>
   *
   * @param schema the layout of the text, as the loader reads it
   * @param settings to write out: the settings of a section of the schema, settings giving such settings through
   *     getters, or settings filling no section, as the loader makes them
   * @param content which keys to write
   * @param withDescriptions true to write the description of each section and key, and a heading per level, as
   *     comments; false for no comment at all
   * @param withDefaultsInDescriptions true to give, in the description of each key replacing one value whose value
   *     differs from its default, that default; only with the descriptions
   * @param file the file the text is for, which the files of the nested settings are named after and written next to
   * @throws PlanItRunTimeException when a key or value at the top level has no getter marked with {@link SettingsRead}
   * @throws IllegalStateException when a section to write holds keys with no value only, which YAML cannot keep
   *     commented out at their depth
   */
  public SettingsYamlWriter(
      SettingsSchema schema,
      Object settings,
      SettingsFileContentType content,
      boolean withDescriptions,
      boolean withDefaultsInDescriptions,
      Path file) {
    this(schema, settings, content, withDescriptions, withDefaultsInDescriptions, file, false);
  }

  /**
   * Constructor, writing the YAML text of settings as the constructor above does, as one file when asked for
   *
   * @param schema the layout of the text, as the loader reads it
   * @param settings to write out, as the constructor above takes them
   * @param content which keys to write
   * @param withDescriptions true to write the description of each section and key, and a heading per level, as
   *     comments; false for no comment at all
   * @param withDefaultsInDescriptions true to give, in the description of each key replacing one value whose value
   *     differs from its default, that default; only with the descriptions
   * @param file the file the text is for, which the files of the nested settings are named after and written next to
   * @param oneFile true to write one file, every nested settings under its key with its keys inline, as the class
   *     javadoc describes; false to write nested settings not sharing the values at the top level to files of their own
   * @throws PlanItRunTimeException when a key or value at the top level has no getter marked with {@link SettingsRead}
   * @throws IllegalStateException when a section to write holds keys with no value only, which YAML cannot keep
   *     commented out at their depth, or, as one file, when nested settings filling a section differ at the top level
   */
  public SettingsYamlWriter(
      SettingsSchema schema,
      Object settings,
      SettingsFileContentType content,
      boolean withDescriptions,
      boolean withDefaultsInDescriptions,
      Path file,
      boolean oneFile) {
    this(schema, settings, content, withDescriptions, withDefaultsInDescriptions, file, oneFile,
        new SimpleYamlWriter(), true);
  }

  /**
   * Constructor writing the YAML text of settings into YAML already started, with or without the header: the whole
   * file, or the keys of nested settings written inline under the key giving them
   *
   * @param schema the layout of the text, as the loader reads it
   * @param settings to write out
   * @param content which keys to write
   * @param withDescriptions true to write descriptions as comments
   * @param withDefaultsInDescriptions true to give the defaults in the descriptions; only with the descriptions
   * @param file the file the text is for
   * @param oneFile true to write every nested settings inline
   * @param yaml to write into
   * @param withHeader true to start with the header line, false for the keys only
   */
  private SettingsYamlWriter(
      SettingsSchema schema,
      Object settings,
      SettingsFileContentType content,
      boolean withDescriptions,
      boolean withDefaultsInDescriptions,
      Path file,
      boolean oneFile,
      SimpleYamlWriter yaml,
      boolean withHeader) {
    this.schema = schema;
    this.content = content;
    this.withDescriptions = withDescriptions;
    this.withDefaultsInDescriptions = withDefaultsInDescriptions;
    this.file = file;
    this.oneFile = oneFile;
    this.yaml = yaml;
    var sections = schema.getSectionSettingsOf(settings);
    var sectionKeys = schema.getSectionKeys().stream().filter(sections::containsKey).collect(Collectors.toList());
    /* the keys and values at the top level are read from the settings themselves when they fill no section, otherwise
     * from those of the first section, which settings holding the sections pass them on to */
    var topLevelSettings = sections.isEmpty() ? settings : sections.get(sectionKeys.get(0));
    var topLevelIndex = SettingsKeyIndex.of(topLevelSettings.getClass());
    var index = SettingsKeyIndex.of(settings.getClass());
    var defaults = content == SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS ||
        (withDescriptions && withDefaultsInDescriptions) ?
        index.createSettings(key -> topLevelIndex.readValue(topLevelSettings, key)) : null;
    Map<String, Object> defaultSections = defaults == null ? Map.of() : schema.getSectionSettingsOf(defaults);
    var topLevelDefaults =
        defaults == null || sections.isEmpty() ? defaults : defaultSections.get(sectionKeys.get(0));
    /* nested settings sharing every value at the top level are written inline, those keys written once, from the
     * first of them; otherwise each to a file of its own */
    var nestedSettings = schema.getNestedSettingsTakingTopLevelKeysOf(settings);
    this.nestedSettingsWrittenInline = !nestedSettings.isEmpty() && shareTopLevelValues(nestedSettings);
    var topLevelKeySettings = nestedSettingsWrittenInline ? nestedSettings.get(0) : topLevelSettings;
    var topLevelKeyDefaults = !nestedSettingsWrittenInline || defaults == null ? topLevelDefaults :
        schema.getNestedSettingsTakingTopLevelKeysOf(defaults).get(0);
    if (withHeader) {
      if (withDescriptions) {
        yaml.addComment(HEADER_DESCRIPTION);
      }
      yaml.addEntry(schema.getHeader().key(), String.valueOf(schema.getHeader().version()));
    }
    for (var topLevelValue : index.getTopLevelValues()) {
      var text = readTopLevelValueText(topLevelSettings, topLevelIndex, topLevelValue.key());
      if (text != null || (isEveryKeyWritten(defaults) && withDescriptions)) {
        addKey(topLevelValue.key(), List.of(topLevelValue.description()), text);
      }
    }
    addKeys(topLevelKeySettings, topLevelKeyDefaults, true);
    for (var key : sectionKeys) {
      if (hasKeysToWrite(sections.get(key), defaultSections.get(key))) {
        addSection(key, schema.getSection(key).description(), sections.get(key), defaultSections.get(key));
      }
    }
  }

  /**
   * The YAML text of the settings, without the files of their nested settings
   *
   * @return the text
   */
  @Override
  public String toString() {
    return yaml.toString();
  }

  /**
   * Write the YAML text of the settings, as UTF-8, to the file the writer is made for, and the file of each of the
   * nested settings a key names next to it
   *
   * @throws IOException when a file cannot be written
   */
  public void write() throws IOException {
    yaml.write(file);
    for (var nestedSettingsWriter : nestedSettingsWriters) {
      nestedSettingsWriter.write();
    }
  }
}
