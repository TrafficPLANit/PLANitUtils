package org.goplanit.utils.settings;

import org.goplanit.utils.containers.RawValueUtils;
import org.goplanit.utils.yaml.SimpleYamlReader;

/**
 * Turns the value of a settings key into a value of a type the settings take, and back, for a type that is neither one
 * value made from its text nor a small section of keys: one that cannot change once made, or comes in several forms
 * <p>
 * The value of a key comes as a raw value. A raw value is the value of a key as read from a file, before it is given a
 * type: text, a list, or keys with values, nested, with text at every leaf. A settings file is read into raw values
 * before a converter sees it. For example, the YAML line {@code location: {latitude: -33.86, longitude: 151.21}} is
 * read by {@link SimpleYamlReader} into the raw value {@code {latitude="-33.86", longitude="151.21"}}, which the loader
 * hands to {@link #fromRawValue(Object)}; {@link #toRawValue(Object)} gives the same form back for writing. A converter
 * reads raw values with {@link RawValueUtils} and knows nothing of the file format.
 * </p>
 * <p>
 * For example, a range written as {@code {min: 1, max: 5}}, made once and without setters, gets a converter
 * </p>
 * <pre>
 * public final class RangeConverter implements SettingsValueConverter&lt;Range&gt; {
 *   public Class&lt;Range&gt; getValueType() { return Range.class; }
 *   public Range fromRawValue(Object rawValue) { ... return new Range(min, max); }
 *   public Object toRawValue(Range range) { return Map.of("min", ..., "max", ...); }
 * }
 * </pre>
 * <p>
 * which, registered on the schema with {@code new SettingsSchema(List.of(new RangeConverter()), ...)}, makes the
 * value of every key whose method takes a {@code Range}. A small section, made with its constructor without arguments
 * and filled through annotated setters, suits most values; a converter is for the rest. It keeps the type free of
 * settings code, so a type of another library can be converted too, and sits next to the type it converts.
 * </p>
 *
 * @param <T> the type converted
 * @author markr
 */
public interface SettingsValueConverter<T> {

  /**
   * The type converted
   *
   * @return the type
   */
  public abstract Class<T> getValueType();

  /**
   * A value of the type from the raw value of a key
   *
   * @param rawValue text, a list, or keys with values, whose values are text, lists or keys with values again
   * @return the value
   * @throws IllegalArgumentException saying why, when the value does not fit; the loader reports it as a value refused
   */
  public abstract T fromRawValue(Object rawValue);

  /**
   * The raw value of a key from a value of the type, for writing settings out as a file, read back by
   * {@link #fromRawValue(Object)} as an equal value
   *
   * @param value to write
   * @return text, a list, or keys with values, as {@link #fromRawValue(Object)} takes them
   */
  public abstract Object toRawValue(T value);
}
