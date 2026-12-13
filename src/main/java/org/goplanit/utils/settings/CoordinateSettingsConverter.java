package org.goplanit.utils.settings;

import org.goplanit.utils.containers.RawValueUtils;
import org.goplanit.utils.math.TypeConversionUtil;
import org.locationtech.jts.geom.Coordinate;

import java.util.LinkedHashMap;
import java.util.Set;

/**
 * Reads and writes a coordinate in settings files by its latitude and longitude, in degrees
 * <p>
 * For example, the settings of a schema registering it, as
 * {@code new SettingsSchema(List.of(new CoordinateSettingsConverter()), MySettings.class)}, take
 * </p>
 * <pre>
 * location: {latitude: -33.86, longitude: 151.21}
 * </pre>
 * <p>
 * It exists so that a location given by hand, such as the corrected location of a stop, cannot have its numbers
 * swapped: they are named, where a coordinate holds them as x and y, the longitude being its x and the latitude its y.
 * A coordinate missing its latitude or longitude, with any other field, or with a value that is no number is refused.
 * </p>
 *
 * @author markr
 */
public final class CoordinateSettingsConverter implements SettingsValueConverter<Coordinate> {

  /** the field of the latitude, in degrees */
  private static final String LATITUDE = "latitude";

  /** the field of the longitude, in degrees */
  private static final String LONGITUDE = "longitude";

  /** the fields a coordinate is given by, each once */
  private static final Set<String> FIELDS = Set.of(LATITUDE, LONGITUDE);

  /** what a coordinate is called in the messages refusing one */
  private static final String COORDINATE = "A coordinate";

  /** Default constructor. */
  public CoordinateSettingsConverter() {
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Class<Coordinate> getValueType() {
    return Coordinate.class;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Coordinate fromRawValue(Object rawValue) {
    var fields = RawValueUtils.asTextFields(rawValue, FIELDS, Set.of(), COORDINATE);
    return new Coordinate(TypeConversionUtil.fromString(fields.get(LONGITUDE), Double.class, null),
        TypeConversionUtil.fromString(fields.get(LATITUDE), Double.class, null));
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Object toRawValue(Coordinate coordinate) {
    var fields = new LinkedHashMap<String, Object>();
    fields.put(LATITUDE, TypeConversionUtil.toString(coordinate.getY()));
    fields.put(LONGITUDE, TypeConversionUtil.toString(coordinate.getX()));
    return fields;
  }
}
