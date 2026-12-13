package org.goplanit.utils.settings;

import org.goplanit.utils.containers.RawValueUtils;
import org.goplanit.utils.math.TypeConversionUtil;
import org.goplanit.utils.unit.DurationWithUnit;
import org.goplanit.utils.unit.TimeUnit;

import java.util.LinkedHashMap;
import java.util.Set;

/**
 * Reads and writes a duration in settings files as its value and unit in one key
 * <p>
 * For example, the settings of a schema registering it, as
 * {@code new SettingsSchema(List.of(new DurationWithUnitSettingsConverter()), MySettings.class)}, take
 * </p>
 * <pre>
 * duration: {value: 30, unit: MINUTE}
 * </pre>
 * <p>
 * It exists so that a duration given in a unit of the user's choice is one key: a later file giving the key replaces
 * the value and the unit together, and settings written out write both as given. The value is read and written as any
 * number key is, and the unit by the name of its type, {@code HOUR}, {@code MINUTE}, {@code SECOND} or
 * {@code MILLISECOND}, as a time unit key is. A duration missing its value or unit, with any other field, with a value
 * that is no number or a unit that is no time unit is refused.
 * </p>
 *
 * @author markr
 */
public final class DurationWithUnitSettingsConverter implements SettingsValueConverter<DurationWithUnit> {

  /** the field of the value */
  private static final String VALUE = "value";

  /** the field of the unit */
  private static final String UNIT = "unit";

  /** the fields a duration is given by, each once */
  private static final Set<String> FIELDS = Set.of(VALUE, UNIT);

  /** what a duration is called in the messages refusing one */
  private static final String DURATION = "A duration";

  /** Default constructor. */
  public DurationWithUnitSettingsConverter() {
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Class<DurationWithUnit> getValueType() {
    return DurationWithUnit.class;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public DurationWithUnit fromRawValue(Object rawValue) {
    var fields = RawValueUtils.asTextFields(rawValue, FIELDS, Set.of(), DURATION);
    return DurationWithUnit.of(TypeConversionUtil.fromString(fields.get(VALUE), Double.class, null),
        TypeConversionUtil.fromString(fields.get(UNIT), TimeUnit.class, null));
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Object toRawValue(DurationWithUnit duration) {
    var fields = new LinkedHashMap<String, Object>();
    fields.put(VALUE, TypeConversionUtil.toString(duration.getValue()));
    fields.put(UNIT, TypeConversionUtil.toString(duration.getUnit()));
    return fields;
  }
}
