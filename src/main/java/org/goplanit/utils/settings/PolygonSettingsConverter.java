package org.goplanit.utils.settings;

import org.goplanit.utils.containers.RawValueUtils;
import org.goplanit.utils.exceptions.ExceptionUtils;
import org.goplanit.utils.geo.PlanitJtsUtils;
import org.goplanit.utils.math.TypeConversionUtil;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Polygon;

import java.util.Map;
import java.util.Set;

/**
 * Reads and writes a polygon in settings files, in degrees of longitude and latitude, as a box by its edges or as WKT
 * <p>
 * For example, the settings of a schema registering it, as
 * {@code new SettingsSchema(List.of(new PolygonSettingsConverter()), MySettings.class)}, take either of
 * </p>
 * <pre>
 * boundingArea: {box: {west: 150.5, east: 151.4, south: -34.2, north: -33.5}}
 * boundingArea: {polygon: "POLYGON ((151.1 -33.95, 151.3 -33.95, 151.3 -33.8, 151.1 -33.8, 151.1 -33.95))"}
 * </pre>
 * <p>
 * It exists so that an area is given the same way in the settings of every reader taking one, such as the area a
 * reader is bounded by. The box has named edges so their order cannot be mixed up, and comes out as its polygon,
 * written as WKT, which is all a polygon keeps of it. A value gives exactly one form; a value in both forms, in neither
 * or in another, a box missing an edge or with an edge that is no number, and WKT of another geometry than a polygon
 * are refused. A converter of a value given in these forms and more reads these two through this one, telling them
 * apart by {@link #BOX_FORM} and {@link #POLYGON_FORM}.
 * </p>
 *
 * @author markr
 */
public final class PolygonSettingsConverter implements SettingsValueConverter<Polygon> {

  /** western edge of a box, in degrees of longitude */
  private static final String WEST = "west";

  /** eastern edge of a box, in degrees of longitude */
  private static final String EAST = "east";

  /** southern edge of a box, in degrees of latitude */
  private static final String SOUTH = "south";

  /** northern edge of a box, in degrees of latitude */
  private static final String NORTH = "north";

  /** the edges a box is given by, each once */
  private static final Set<String> EDGES = Set.of(WEST, EAST, SOUTH, NORTH);

  /** Default constructor. */
  public PolygonSettingsConverter() {
  }

  /**
   * The polygon of a box, by its edges in degrees
   *
   * @param value of the form
   * @return the polygon
   * @throws IllegalArgumentException when an edge is missing, is no number, or another field is given
   */
  private static Polygon boxOf(Object value) {
    var edges = RawValueUtils.asTextFields(value, EDGES, Set.of(), "A box");
    return PlanitJtsUtils.create2DPolygon(new Envelope(
        TypeConversionUtil.fromString(edges.get(WEST), Double.class, null),
        TypeConversionUtil.fromString(edges.get(EAST), Double.class, null),
        TypeConversionUtil.fromString(edges.get(SOUTH), Double.class, null),
        TypeConversionUtil.fromString(edges.get(NORTH), Double.class, null)));
  }

  /**
   * The polygon of WKT
   *
   * @param value of the form
   * @return the polygon
   * @throws IllegalArgumentException when the value is no text, or not the WKT of a polygon
   */
  private static Polygon polygonOf(Object value) {
    var wkt = RawValueUtils.asText(value);
    ExceptionUtils.throwIllegalArgumentIf(wkt == null, "A polygon is given as WKT text");
    return PlanitJtsUtils.createPolygonFromWkt(wkt);
  }

  /** form of a polygon given as a box, by its edges */
  public static final String BOX_FORM = "box";

  /** form of a polygon given as WKT */
  public static final String POLYGON_FORM = "polygon";

  /**
   * {@inheritDoc}
   */
  @Override
  public Class<Polygon> getValueType() {
    return Polygon.class;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Polygon fromRawValue(Object rawValue) {
    var forms = RawValueUtils.asMap(rawValue);
    ExceptionUtils.throwIllegalArgumentIf(forms == null || forms.size() != 1,
        "A polygon is exactly one of %s or %s", BOX_FORM, POLYGON_FORM);
    var form = forms.entrySet().iterator().next();
    switch (form.getKey()) {
    case BOX_FORM:
      return boxOf(form.getValue());
    case POLYGON_FORM:
      return polygonOf(form.getValue());
    default:
      throw new IllegalArgumentException(String.format("A polygon is exactly one of %s or %s, not %s", BOX_FORM,
          POLYGON_FORM, form.getKey()));
    }
  }

  /**
   * {@inheritDoc}
   *
   * @return the polygon as WKT, under {@link #POLYGON_FORM}
   */
  @Override
  public Object toRawValue(Polygon polygon) {
    return Map.of(POLYGON_FORM, polygon.toText());
  }
}
