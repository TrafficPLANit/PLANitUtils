package org.goplanit.utils.containers;

import org.goplanit.utils.exceptions.ExceptionUtils;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Utilities for raw values. A raw value is the value of a key as read from a file, before it is given a type: text, a
 * list, or keys with values, nested, with text at every leaf, the keys in the order of the file
 * <p>
 * For example, the YAML line {@code location: {latitude: -33.86, longitude: 151.21}} is read into keys with values,
 * {@code location} holding {@code {latitude="-33.86", longitude="151.21"}}, of which
 * </p>
 * <pre>
 * var fields = RawValueUtils.asTextFields(location, Set.of("latitude", "longitude"), Set.of(), "A coordinate");
 * </pre>
 * <p>
 * gives the text of each field. A key path names where a value sits in a raw value, such as
 * {@code network.highway.active} or {@code modes[1]}; it is not a path through a network.
 * </p>
 * <p>
 * A file is read into raw values and written from them, so the code reading a file and the code giving its values a
 * meaning share this form. These utilities sit below both, so neither depends on the other to read the form they
 * share: the YAML reader and writer build key paths with them, and the settings read their values with them.
 * </p>
 */
public final class RawValueUtils {

  /** Not instantiable, everything is static */
  private RawValueUtils() {
  }

  /**
   * The key path of a key in a map: {@code network.highway} and {@code active} give {@code network.highway.active},
   * and an empty key path and {@code network} give {@code network}
   *
   * @param keyPath of the map, empty at the top level
   * @param key in the map
   * @return the key path of the key, with a dot between nested maps
   */
  public static String appendKey(String keyPath, String key) {
    return keyPath.isEmpty() ? key : keyPath + "." + key;
  }

  /**
   * The key path of an entry of a list: {@code modes} and 1 give {@code modes[1]}
   *
   * @param keyPath of the list
   * @param index of the entry, from 0
   * @return the key path of the entry
   */
  public static String appendEntryIndex(String keyPath, int index) {
    return keyPath + "[" + index + "]";
  }

  /**
   * A raw value as text, such as {@code asText(topLevel.get("name"))}
   *
   * @param value a raw value
   * @return its text, null when it is a list or a map
   */
  public static String asText(Object value) {
    return value instanceof String ? (String) value : null;
  }

  /**
   * A raw value as keys with values, such as {@code asMap(topLevel.get("lanes"))}, the keys in the order of the file
   *
   * @param value a raw value
   * @return the map, null when it is text or a list
   */
  @SuppressWarnings("unchecked")
  public static Map<String, Object> asMap(Object value) {
    return value instanceof Map ? (Map<String, Object>) value : null;
  }

  /**
   * A raw value as fields each holding one text, such as {@code {value: 30, unit: MINUTE}}, checked against the
   * fields it must and may have: {@code asTextFields(value, Set.of("value", "unit"), Set.of(), "A duration")}
   *
   * @param rawValue a raw value
   * @param required the fields it must have
   * @param optional the fields it may have besides
   * @param what the value is, to start the messages with, such as {@code A duration}
   * @return the text of each field given, in the order of the file
   * @throws IllegalArgumentException when the value is no map, misses a required field, has a field neither required
   *     nor optional, or has a field holding no single text
   */
  public static Map<String, String> asTextFields(Object rawValue, Set<String> required, Set<String> optional,
      String what) {
    var fields = asMap(rawValue);
    ExceptionUtils.throwIllegalArgumentIf(fields == null, "%s is not given by its fields", what);
    var texts = new LinkedHashMap<String, String>();
    for (var field : fields.entrySet()) {
      ExceptionUtils.throwIllegalArgumentIf(!required.contains(field.getKey()) && !optional.contains(field.getKey()),
          "%s has no field %s", what, field.getKey());
      var text = asText(field.getValue());
      ExceptionUtils.throwIllegalArgumentIf(text == null, "%s has a field %s that is not a single value", what,
          field.getKey());
      texts.put(field.getKey(), text);
    }
    for (var field : required) {
      ExceptionUtils.throwIllegalArgumentIf(!texts.containsKey(field), "%s misses its %s", what, field);
    }
    return texts;
  }
}
