package org.goplanit.utils.settings;

import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.math.TypeConversionUtil;
import org.goplanit.utils.reflection.AnnotationUtils;
import org.goplanit.utils.reflection.ReflectionUtils;
import org.goplanit.utils.settings.annotations.NestedSettingsKey;
import org.goplanit.utils.settings.annotations.SettingsHeader;
import org.goplanit.utils.settings.annotations.SettingsKeyEffect;
import org.goplanit.utils.settings.annotations.SettingsKeyLevel;
import org.goplanit.utils.settings.annotations.SettingsRead;
import org.goplanit.utils.settings.annotations.SettingsTopLevelValue;
import org.goplanit.utils.settings.annotations.SettingsSection;
import org.goplanit.utils.settings.annotations.SettingsWrite;

import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The settings keys of one settings class, found through its annotations, with the method that writes each key or
 * former key and the getter that reads it, the level of each key and section, which keys sit at the top level, the
 * getter of each section and of the nested settings each key giving nested settings fills, and the keys at the top
 * level its
 * constructor takes
 * <p>
 * For example, for a class whose method {@code setMaximumReachMeters(double)} carries
 * {@code @SettingsWrite(key = "maximumReachMeters", formerKeys = {"maximumReachInMeters"}, ...)}, both keys find that
 * method, the second as a former key. Each class is looked through once, on first use, and its index kept, since the
 * methods of a class do not change while a program runs. A mistake in the annotations, such as two methods taking one
 * key, is an error in the code rather than in a file, so it throws at once instead of being reported as a problem.
 * Keys and sections go in writing order: by level, then by the class first annotating their method, the keys of a class
 * before those of the classes extending it, then by name. A settings file holds them in that order and nested sections
 * apply in it, so the loader and the writer share it.
 * </p>
 *
 * @author markr
 */
final class SettingsKeyIndex {

  /** the index of each settings class met so far */
  private static final Map<Class<?>, SettingsKeyIndex> INDEXES = new ConcurrentHashMap<>();

  /**
   * Check a method takes as many arguments as its annotation needs
   *
   * @param method to check
   * @param count of arguments needed
   * @throws PlanItRunTimeException when it takes another number
   */
  private static void checkArgumentCount(Method method, int count) {
    PlanItRunTimeException.throwIf(method.getParameterCount() != count,
        "Method %s takes %d arguments, its settings annotation needs %d", method, method.getParameterCount(), count);
  }

  /** the class indexed */
  private final Class<?> settingsClass;

  /** the method writing each key */
  private final Map<String, Method> writes = new HashMap<>();

  /** the getter reading the whole value of each key, the keys at the top level the constructor takes included */
  private final Map<String, Method> reads = new HashMap<>();

  /** the level of each key and section */
  private final Map<String, SettingsKeyLevel> levels = new HashMap<>();

  /** the class first annotating the method of each key and section, the class whose keys it is written with */
  private final Map<String, Class<?>> firstAnnotatingClasses = new HashMap<>();

  /** the method writing each former key, under that former key */
  private final Map<String, Method> formerWrites = new HashMap<>();

  /** the methods of the keys at the top level of the sources: writes, and getters of keys giving nested settings */
  private final Set<Method> topLevelKeyMethods = new HashSet<>();

  /** the getter of each section */
  private final Map<String, Method> sectionGetters = new HashMap<>();

  /** the getter of the nested settings each key giving nested settings fills */
  private final Map<String, Method> nestedSettingsGetters = new HashMap<>();

  /**
   * values at the top level the constructor taking top level values takes, in the order of its parameters, empty
   * without one
   */
  private final List<SettingsTopLevelValue> topLevelValues = new ArrayList<>();

  /** the constructor taking top level values, null without one */
  private Constructor<?> topLevelValueConstructor;

  /**
   * Index the annotated public methods of a class, inherited ones included, and its public constructor taking top level
   * values. An override of an annotated method repeats the annotation, since Java does not pass annotations on to
   * overrides
   *
   * @param settingsClass to index
   * @throws PlanItRunTimeException when two methods take one key or read one key, a method takes the wrong number of
   *     arguments, or a constructor takes top level values the way {@link SettingsTopLevelValue} does not allow
   */
  private SettingsKeyIndex(Class<?> settingsClass) {
    this.settingsClass = settingsClass;
    var headerClass = AnnotationUtils.findNearestClassDeclaring(settingsClass, SettingsHeader.class);
    /* settings filling no section take every key of their class at the top level; settings filling a section take
     * there the keys of the class declaring the header, when the classes of the sections share it, so it fills none
     * itself. A key giving nested settings sits at the top level also in settings without a header, which hold nested
     * settings at the top level of the sources they are made from, as a class of a nested section never gives any */
    var fillsSection = AnnotationUtils.findNearestClassDeclaring(settingsClass, SettingsSection.class) != null;
    var fillsNoSection = headerClass != null && !fillsSection;
    var topLevelKeyClass = headerClass != null && headerClass.getDeclaredAnnotation(SettingsSection.class) == null ?
        headerClass : null;
    for (var method : settingsClass.getMethods()) {
      var write = method.getAnnotation(SettingsWrite.class);
      if (write != null) {
        checkArgumentCount(method, write.effect() == SettingsKeyEffect.PUT_EACH ? 2 : 1);
        register(writes, write.key(), method);
        Arrays.stream(write.formerKeys()).forEach(formerKey -> register(formerWrites, formerKey, method));
        if (fillsNoSection || method.getDeclaringClass() == topLevelKeyClass) {
          topLevelKeyMethods.add(method);
        }
        indexLevelAndFirstAnnotatingClass(write.key(), write.level(), method, SettingsWrite.class);
      }
      var read = method.getAnnotation(SettingsRead.class);
      if (read != null) {
        checkArgumentCount(method, 0);
        PlanItRunTimeException.throwIf(reads.containsKey(read.key()), "Settings key %s is read by both %s and %s",
            read.key(), reads.get(read.key()), method);
        reads.put(read.key(), method);
      }
      var section = method.getAnnotation(SettingsSection.class);
      if (section != null) {
        checkArgumentCount(method, 0);
        register(sectionGetters, section.key(), method);
        indexLevelAndFirstAnnotatingClass(section.key(), section.level(), method, SettingsSection.class);
      }
      var nestedSettingsKey = method.getAnnotation(NestedSettingsKey.class);
      if (nestedSettingsKey != null) {
        checkArgumentCount(method, 0);
        register(nestedSettingsGetters, nestedSettingsKey.key(), method);
        if (!fillsSection || method.getDeclaringClass() == topLevelKeyClass) {
          topLevelKeyMethods.add(method);
        }
        indexLevelAndFirstAnnotatingClass(nestedSettingsKey.key(), nestedSettingsKey.level(), method,
            NestedSettingsKey.class);
      }
    }
    indexTopLevelValueConstructor(settingsClass);
  }

  /**
   * Register the method of a key, a key being taken once only, whether as key, former key, section or key giving nested
   * settings
   *
   * @param target the map to register it in
   * @param key to register
   * @param method of the key
   * @throws PlanItRunTimeException when the key is taken already, or is the key a source names settings files by
   */
  private void register(Map<String, Method> target, String key, Method method) {
    PlanItRunTimeException.throwIf(SettingsSchema.SETTINGS_FILES_KEY.equals(key),
        "Settings key %s of %s is the key a source names settings files by", key, method);
    var taken = Optional.ofNullable(writes.get(key)).or(() -> Optional.ofNullable(formerWrites.get(key)))
        .or(() -> Optional.ofNullable(sectionGetters.get(key)))
        .or(() -> Optional.ofNullable(nestedSettingsGetters.get(key)));
    PlanItRunTimeException.throwIf(taken.isPresent(), "Settings key %s is taken by both %s and %s", key,
        taken.orElse(null), method);
    target.put(key, method);
  }

  /**
   * Index the level of a key or section and the class first annotating its method, which with its name place it in
   * writing order
   *
   * @param key of the key or section
   * @param level of the key or section
   * @param method carrying its annotation
   * @param annotationType of that annotation
   */
  private void indexLevelAndFirstAnnotatingClass(String key, SettingsKeyLevel level, Method method,
      Class<? extends Annotation> annotationType) {
    levels.put(key, level);
    firstAnnotatingClasses.put(key, AnnotationUtils.findClassFirstAnnotating(method, annotationType));
  }

  /**
   * Index the keys of the public constructor of a class taking top level values, every parameter of which carries
   * {@link SettingsTopLevelValue}, and the constructor itself
   *
   * @param settingsClass to index
   * @throws PlanItRunTimeException when a constructor takes top level values the way {@link SettingsTopLevelValue} does
   *     not allow: some parameters only, a value of a type no text converts to
   *     ({@link TypeConversionUtil#isConvertibleFromString(Class)}), or in more than one constructor
   */
  private void indexTopLevelValueConstructor(Class<?> settingsClass) {
    for (var constructor : settingsClass.getConstructors()) {
      var parameters = constructor.getParameters();
      var topLevelValues = Arrays.stream(parameters)
          .map(parameter -> parameter.getAnnotation(SettingsTopLevelValue.class)).filter(Objects::nonNull)
          .collect(Collectors.toList());
      if (topLevelValues.isEmpty()) {
        continue;
      }
      PlanItRunTimeException.throwIf(topLevelValues.size() != parameters.length,
          "Every parameter of %s takes a top level value, or none does", constructor);
      PlanItRunTimeException.throwIf(!this.topLevelValues.isEmpty(),
          "%s has more than one constructor taking top level values", settingsClass.getName());
      PlanItRunTimeException.throwIf(
          Arrays.stream(parameters).anyMatch(parameter -> !TypeConversionUtil.isConvertibleFromString(
              parameter.getType())),
          "Each top level value is one value made from its text, %s takes other values", constructor);
      this.topLevelValues.addAll(topLevelValues);
      this.topLevelValueConstructor = constructor;
    }
  }

  /**
   * The keys among the given ones without a plus or minus suffix, in writing order: a list's {@code +} and {@code -}
   * forms are left out, as the whole list is written through its getter
   *
   * @param keys to order, of keys and sections
   * @return the keys, in order
   */
  private List<String> keysWithoutPlusMinusSuffixInWritingOrder(Stream<String> keys) {
    return keys.filter(SettingsKeyIndex::isKeyWithoutPlusMinusSuffix).sorted(inWritingOrder())
        .collect(Collectors.toList());
  }

  /** suffix of a key that removes entries from a list, such as {@code types-} */
  public static final String REMOVE_SUFFIX = "-";

  /** suffix of a key that adds entries to a list, such as {@code types+} */
  public static final String ADD_SUFFIX = "+";

  /**
   * Where a key comes when the forms of one list in a section apply: the whole list first, then the removals, then
   * the additions. For example {@code types: [a, b]}, {@code types-: [b]} and {@code types+: [c]} give {@code [a, c]},
   * in whatever order they are written
   *
   * @param key to place
   * @return 0 for a key without a plus or minus suffix, 1 for one ending in {@code -}, 2 for one ending in {@code +}
   */
  public static int applyingOrderOfListForm(String key) {
    return key.endsWith(REMOVE_SUFFIX) ? 1 : (key.endsWith(ADD_SUFFIX) ? 2 : 0);
  }

  /**
   * Whether a key is written without a {@code +} or {@code -} suffix, such as {@code types} rather than {@code types+}
   * or {@code types-}
   *
   * @param key to check
   * @return true for a key without a plus or minus suffix
   */
  public static boolean isKeyWithoutPlusMinusSuffix(String key) {
    return !key.endsWith(REMOVE_SUFFIX) && !key.endsWith(ADD_SUFFIX);
  }

  /**
   * The list a key belongs to: the key without its {@code +} or {@code -}
   *
   * @param key as given in the source
   * @return the key of the whole list, the key itself when it has no plus or minus suffix
   */
  public static String listKeyOf(String key) {
    return isKeyWithoutPlusMinusSuffix(key) ? key : key.substring(0, key.length() - 1);
  }

  /**
   * The settings keys of a settings class, looked through on first use
   *
   * @param settingsClass to get the keys of
   * @return its index
   * @throws PlanItRunTimeException when its annotations are wrong, as the constructor says
   */
  public static SettingsKeyIndex of(Class<?> settingsClass) {
    return INDEXES.computeIfAbsent(settingsClass, SettingsKeyIndex::new);
  }

  /**
   * The method writing a key
   *
   * @param key to find
   * @return the method, null when the class has no such key
   */
  public Method findWrite(String key) {
    return writes.get(key);
  }

  /**
   * The whole value of a key of settings of the class, through the getter marked with {@link SettingsRead}
   *
   * @param settings to read
   * @param key to read, a key at the top level the constructor takes included
   * @return the value, null when the key has none
   * @throws PlanItRunTimeException when the class has no getter for the key, a mistake in its annotations
   */
  public Object readValue(Object settings, String key) {
    var read = reads.get(key);
    PlanItRunTimeException.throwIf(read == null, "Settings key %s of %s has no getter marked with @SettingsRead", key,
        settingsClass.getName());
    return ReflectionUtils.invoke(read, settings);
  }

  /**
   * The level of a key or section
   *
   * @param key of the key or section
   * @return the level, null when the class has no such key or section
   */
  public SettingsKeyLevel getLevel(String key) {
    return levels.get(key);
  }

  /**
   * The order settings are written out in, which nested sections apply in too: by level, then by the class first
   * annotating the method of each, the keys of a class before those of the classes extending it, then by name. The more
   * general settings of a section so apply before the more particular ones below it, and the keys a class shares with
   * every class extending it come first, also when a class extending it overrides their method
   *
   * @return the order of the keys and sections of the class
   */
  public Comparator<String> inWritingOrder() {
    return Comparator.comparing((String key) -> levels.get(key))
        .thenComparingInt(key -> ReflectionUtils.countSuperclasses(firstAnnotatingClasses.get(key)))
        .thenComparing(Comparator.naturalOrder());
  }

  /**
   * The keys at the top level of a settings file without a plus or minus suffix, the keys giving nested settings there
   * included, in writing order
   *
   * @return the keys, in order, the {@code +} and {@code -} forms of a list left out
   */
  public List<String> getTopLevelKeysInWritingOrder() {
    var keys = Stream.concat(writes.entrySet().stream(), nestedSettingsGetters.entrySet().stream())
        .filter(entry -> topLevelKeyMethods.contains(entry.getValue()))
        .map(Map.Entry::getKey);
    return keysWithoutPlusMinusSuffixInWritingOrder(keys);
  }

  /**
   * The keys of a section without a plus or minus suffix, the keys giving nested settings there, and its nested
   * sections, in writing order
   *
   * @return the keys and sections, in order, the {@code +} and {@code -} forms of a list left out
   */
  public List<String> getSectionEntryKeysInWritingOrder() {
    var keys = Stream.concat(writes.entrySet().stream(), nestedSettingsGetters.entrySet().stream())
        .filter(entry -> !topLevelKeyMethods.contains(entry.getValue()))
        .map(Map.Entry::getKey);
    return keysWithoutPlusMinusSuffixInWritingOrder(Stream.concat(keys, sectionGetters.keySet().stream()));
  }

  /**
   * The method writing a key by a name it had before
   *
   * @param formerKey to find
   * @return the method, null when no key had that name
   */
  public Method findFormerWrite(String formerKey) {
    return formerWrites.get(formerKey);
  }

  /**
   * Whether the key of a method sits at the top level of the sources, rather than in a section: any key of settings
   * filling no section, or one declared on the class giving the header above the sections. The method writes the key,
   * or is the getter of the nested settings the key gives
   *
   * @param keyMethod method writing a key, or getter of nested settings a key gives
   * @return true when its key sits at the top level
   */
  public boolean isAtTopLevel(Method keyMethod) {
    return topLevelKeyMethods.contains(keyMethod);
  }

  /**
   * The getter of a section
   *
   * @param key of the section
   * @return the getter, null when the class has no such section
   */
  public Method findSectionGetter(String key) {
    return sectionGetters.get(key);
  }

  /**
   * The getter of the nested settings a key gives
   *
   * @param key giving the nested settings
   * @return the getter, null when the class has no such key
   */
  public Method findNestedSettingsGetter(String key) {
    return nestedSettingsGetters.get(key);
  }

  /**
   * The getters of the nested settings the keys giving nested settings give, in the writing order of their keys
   *
   * @return the getters, empty when the class has no such key
   */
  public List<Method> getNestedSettingsGettersInWritingOrder() {
    return nestedSettingsGetters.keySet().stream()
        .sorted(inWritingOrder())
        .map(nestedSettingsGetters::get)
        .collect(Collectors.toList());
  }

  /**
   * The keys at the top level of the sources its constructor taking top level values takes
   *
   * @return the keys, in the order of its parameters, empty when it has no such constructor
   */
  public List<String> getTopLevelValueKeys() {
    return topLevelValues.stream().map(SettingsTopLevelValue::key).collect(Collectors.toUnmodifiableList());
  }

  /**
   * The values at the top level of the sources its constructor taking top level values takes
   *
   * @return their annotations, in the order of its parameters, empty when it has no such constructor
   */
  public List<SettingsTopLevelValue> getTopLevelValues() {
    return Collections.unmodifiableList(topLevelValues);
  }

  /**
   * The type the constructor taking top level values takes a key at the top level as, such as {@code String} for a
   * country or an enum for a choice among its constants
   *
   * @param key of a value at the top level the constructor takes
   * @return the type of its parameter, null when the constructor takes no such key
   */
  public Class<?> findTopLevelValueType(String key) {
    var parameterIndex = getTopLevelValueKeys().indexOf(key);
    return parameterIndex < 0 ? null : topLevelValueConstructor.getParameterTypes()[parameterIndex];
  }

  /**
   * Settings of the class: made with its constructor taking top level values when every one of them is given, otherwise
   * with its constructor taking nothing
   *
   * @param topLevelValueOf the value of a key at the top level, of the type its parameter takes
   *     ({@link #findTopLevelValueType(String)}), null when it is not given
   * @return the settings
   */
  public Object createSettings(Function<String, Object> topLevelValueOf) {
    var values = topLevelValues.stream().map(topLevelValue -> topLevelValueOf.apply(topLevelValue.key())).toArray();
    var allGiven = values.length > 0 && Arrays.stream(values).allMatch(Objects::nonNull);
    return allGiven ? ReflectionUtils.createInstance(topLevelValueConstructor, values) :
        ReflectionUtils.createInstance(settingsClass.getName());
  }

  /**
   * Whether the class has keys, so it can be a small section, the value of a key
   *
   * @return true when it has at least one key or section
   */
  public boolean hasKeys() {
    return !writes.isEmpty() || !sectionGetters.isEmpty();
  }
}
