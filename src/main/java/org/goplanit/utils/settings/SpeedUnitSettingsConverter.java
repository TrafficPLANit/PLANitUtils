package org.goplanit.utils.settings;

import org.goplanit.utils.containers.RawValueUtils;
import org.goplanit.utils.math.TypeConversionUtil;
import org.goplanit.utils.unit.DistanceUnit;
import org.goplanit.utils.unit.SpeedUnit;
import org.goplanit.utils.unit.TimeUnit;

import java.util.LinkedHashMap;
import java.util.Set;

/**
 * Reads and writes a speed unit in settings files as its distance and time unit in one key
 * <p>
 * For example, the settings of a schema registering it, as
 * {@code new SettingsSchema(List.of(new SpeedUnitSettingsConverter()), MySettings.class)}, take
 * </p>
 * <pre>
 * speedUnits: {distance: MILE, time: HOUR}
 * </pre>
 * <p>
 * It exists so that a speed unit, a distance per a time, is one key: a later file giving the key replaces both parts
 * together, and settings written out write both. Each part is given by the name of its unit type, as a distance or
 * time unit key is: {@code KM}, {@code METER}, {@code MILE}, {@code FOOT} or {@code NAUTICAL_MILE} for the
 * distance, {@code HOUR}, {@code MINUTE}, {@code SECOND} or {@code MILLISECOND} for the time. A speed unit missing a
 * part, with any other field, or with a part of the wrong kind, as in {@code {distance: HOUR, time: HOUR}}, is
 * refused.
 * </p>
 *
 * @author markr
 */
public final class SpeedUnitSettingsConverter implements SettingsValueConverter<SpeedUnit> {

  /** the field of the distance unit */
  private static final String DISTANCE = "distance";

  /** the field of the time unit */
  private static final String TIME = "time";

  /** the fields a speed unit is given by, each once */
  private static final Set<String> FIELDS = Set.of(DISTANCE, TIME);

  /** what a speed unit is called in the messages refusing one */
  private static final String SPEED_UNIT = "A speed unit";

  /** Default constructor. */
  public SpeedUnitSettingsConverter() {
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Class<SpeedUnit> getValueType() {
    return SpeedUnit.class;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public SpeedUnit fromRawValue(Object rawValue) {
    var fields = RawValueUtils.asTextFields(rawValue, FIELDS, Set.of(), SPEED_UNIT);
    return SpeedUnit.of(TypeConversionUtil.fromString(fields.get(DISTANCE), DistanceUnit.class, null),
        TypeConversionUtil.fromString(fields.get(TIME), TimeUnit.class, null));
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Object toRawValue(SpeedUnit speedUnit) {
    var fields = new LinkedHashMap<String, Object>();
    fields.put(DISTANCE, TypeConversionUtil.toString(speedUnit.getDistanceUnit()));
    fields.put(TIME, TypeConversionUtil.toString(speedUnit.getTimeUnit()));
    return fields;
  }
}
