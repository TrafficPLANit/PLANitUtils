package org.goplanit.utils.geo;

import java.text.DecimalFormat;
import java.util.*;
import java.util.function.Consumer;
import java.util.logging.Logger;

import org.geotools.api.geometry.Position;
import org.geotools.api.referencing.crs.CoordinateReferenceSystem;
import org.geotools.api.referencing.operation.CoordinateOperationFactory;
import org.geotools.api.referencing.operation.MathTransform;
import org.geotools.geometry.jts.JTS;
import org.geotools.geometry.jts.JTSFactoryFinder;
import org.geotools.referencing.ReferencingFactoryFinder;
import org.geotools.util.factory.Hints;
import org.goplanit.utils.exceptions.PlanItException;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.math.Precision;
import org.goplanit.utils.misc.Pair;
import org.locationtech.jts.algorithm.Angle;
import org.locationtech.jts.algorithm.RobustDeterminant;
import org.locationtech.jts.geom.*;
import org.locationtech.jts.io.ParseException;
import org.locationtech.jts.io.WKTReader;
import org.locationtech.jts.linearref.LengthIndexedLine;
import org.locationtech.jts.linearref.LinearLocation;
import org.locationtech.jts.linearref.LocationIndexedLine;
import org.locationtech.jts.operation.linemerge.LineMerger;
//import org.opengis.geometry.DirectPosition;
//import org.opengis.geometry.coordinate.PointArray;
//import org.geotools.api.referencing.crs.CoordinateReferenceSystem;

/**
 * General geographic related utils utilising the JTS API.
 * <p>
 * PLANit holds every geometry, such as a node's position or a link's line string, as a JTS geometry, which carries no
 * coordinate reference system: its coordinates are easting or longitude first in the system its network or zoning
 * holds. These utils make such geometries, measure and change them in the plane, and transform them from one system to
 * another, for example a network read from OpenStreetMap in WGS84 to the projected system of its country, in metres.
 * Measures on the earth, which need the system, are in {@link PlanitJtsCrsUtils}.
 * </p>
 *
 * @author markr
 *
 */
public class PlanitJtsUtils {

  /** the logger */
  private static final Logger LOGGER = Logger.getLogger(PlanitJtsUtils.class.getCanonicalName());
  

  /** jts geometry factory, jts geometry differs from opengis implementation by not carrying the crs and being more
   * lightweight */
  protected static final GeometryFactory jtsGeometryFactory = JTSFactoryFinder.getGeometryFactory();
   
  /** Default constructor. */
  public PlanitJtsUtils() {
  }

  /**
   * Convenience method that wraps the geotools findMathTransform by catching exceptions as well as allowing for a
   * lenient transformer. The systems are taken as they are, easting or longitude first as every system made from a code
   * by {@link PlanitCrsUtils#createCoordinateReferenceSystem(String)} is, so a transform between two of them keeps the
   * easting or longitude first
   *
   * @param sourceCRS      the source
   * @param destinationCRS the destination
   * @return transformer
   */
  public static MathTransform findMathTransform(
          CoordinateReferenceSystem sourceCRS, CoordinateReferenceSystem destinationCRS){
    PlanItRunTimeException.throwIfNull(sourceCRS,
            "source coordinate reference system null when creating math transform");
    PlanItRunTimeException.throwIfNull(destinationCRS,
            "destination coordinate reference system null when creating math transform");
    PlanitCrsUtils.silenceHsqlLogging();

    try {
      /* allows for some lenience in transformation due to different datums */
      CoordinateOperationFactory factory =
          ReferencingFactoryFinder.getCoordinateOperationFactory(new Hints(Hints.LENIENT_DATUM_SHIFT, Boolean.TRUE));
      return factory.createOperation(sourceCRS, destinationCRS).getMathTransform();
    } catch (Exception e) {
      throw new PlanItRunTimeException(
              String.format("error during creation of transformer from CRS %s to CRS %s",
                      sourceCRS.toString(), destinationCRS.toString()), e);
    }

  }

  /**
   * Transform given geometry based on provided transformer,
   * checked exceptions are converted to PLANitRunTimeException instead
   *
   * @param geometry to transform
   * @param transformer to apply transformation
   * @return transformed geometry
   */
  public static Geometry transformGeometry(Geometry geometry, MathTransform transformer){
    try {
      return JTS.transform(geometry, transformer);
    }catch(Exception e){
      throw new PlanItRunTimeException("Unable to transform geometry %s",geometry, e);
    }
  }

  /**
   * Transform given geometry based on provided transformer, If transformer is not available original geometry
   * is returned, only when transformation fails issue is logged and null is returned
   *
   * @param geometry to transform
   * @param transformer to apply transformation
   * @return transformed geometry
   */
  public static Geometry transformGeometrySafe(Geometry geometry, MathTransform transformer){
    if(geometry == null){
      LOGGER.severe("Geometry absent, unable to perform transformation");
      return null;
    }

    try {
      if(transformer!=null) {
        return JTS.transform(geometry, transformer);
      }
      return geometry;
    }catch (Exception e) {
      LOGGER.severe(e.getMessage());
      LOGGER.severe(String.format("Unable to transform geometry from %s ",geometry.toString()));
    }
    return null;
  }

  /**
   * Transform the spanning coordinates of envelope to difference CRS
   * @param envelope to transform
   * @param crsTransform to apply
   * @return transformed envelope
   */
  public static Envelope transformEnvelope(Envelope envelope, MathTransform crsTransform){
    var minPoint = createPoint(new Coordinate(envelope.getMinX(),envelope.getMinY()));
    var maxPoint = createPoint(new Coordinate(envelope.getMaxX(),envelope.getMaxY()));
    var transformedMinPoint = transformGeometry(minPoint,crsTransform);
    var transformedMaxPoint = transformGeometry(maxPoint,crsTransform);
    return new Envelope(transformedMinPoint.getCoordinate(),transformedMaxPoint.getCoordinate());
  }

  /**
   * create a coordinate by mapping ordinate 0 to x and ordinate 1 to y on the open gis DirecPosition
   * 
   * @param position in opengis format
   * @return JTS coordinate created
   */
  public static Coordinate createCoordinate(Position position) {
    return new Coordinate(position.getOrdinate(0), position.getOrdinate(1));
  }
  
  /**
   * Create JTS point object from coordinate
   * 
   * @param coordinate to use
   * @return point object representing the location
   */
  public static Point createPoint(Coordinate coordinate) {
    return jtsGeometryFactory.createPoint(coordinate);
  }  

  /**
   * Create JTS point object from X- and Y-coordinates
   * 
   * @param xCoordinate X-coordinate (longitude assumed)
   * @param yCoordinate Y-coordinate (latitude assumed)
   * @return point object representing the location
   */
  public static Point createPoint(Number xCoordinate, Number yCoordinate) {
    Coordinate coordinate = new Coordinate(xCoordinate.doubleValue(), yCoordinate.doubleValue());
    return createPoint(coordinate);
  }
  
  /** create a line segment
   * 
   * @param coordinate1 first coordinate
   * @param coordinate2 second coordinate
   * @return created line segment
   */
  public static LineSegment createLineSegment(Coordinate coordinate1, Coordinate coordinate2) {
    return new LineSegment(coordinate1, coordinate2);
  }

  /**
   * Create a Coordinate array from the doubles passed in (list of doubles containing x1,y1,x2,y2,etc. coordinates
   *
   * @param coordinateList source
   * @return created coordinate array
   */
  public static Coordinate[] createCoordinates(List<Double> coordinateList){
    PlanItRunTimeException.throwIf(coordinateList.size() % 2 != 0,
            "coordinate list must contain an even number of entries to correctly identify (x,y) pairs");
    Iterator<Double> iter = coordinateList.iterator();
    Coordinate[] coordinateArray = new Coordinate[coordinateList.size() / 2];
    int index = 0;
    while (iter.hasNext()) {
      coordinateArray[index++] = new Coordinate(iter.next(), iter.next());
    }
    return coordinateArray;
  }

  /**
   * Create a JTS line string from the doubles passed in (list of doubles containing x1,y1,x2,y2,etc. coordinates
   * 
   * @param coordinateList source
   * @return created line string
   */
  public static LineString createLineString(List<Double> coordinateList){
    return createLineString(createCoordinates(coordinateList));
  }

  /**
   * Based on the csv string construct a JTS line string
   * 
   * @param value the values containing the x,y coordinates in the crs of this instance
   * @param ts    tuple separating character
   * @param cs    comma separating character
   * @return the LineString created from the String
   */
  public static LineString createLineString(String value, char ts, char cs){
    List<Double> coordinateDoubleList = new ArrayList<>();
    String[] tupleString = value.split("[" + ts + "]");
    for(String xyCoordinateString : tupleString) {
      String[] coordinateString = xyCoordinateString.split("[" + cs + "]");
      if (coordinateString.length != 2) {
        throw new PlanItRunTimeException(
                String.format("invalid coordinate encountered, expected two coordinates in tuple, but found %d",
                        coordinateString.length));
      }
      coordinateDoubleList.add(Double.parseDouble(coordinateString[0]));
      coordinateDoubleList.add(Double.parseDouble(coordinateString[1]));
    }
    return createLineString(coordinateDoubleList);
  }

  /**
   * Create a line string from the passed in coordinates
   * 
   * @param coordinates source
   * @return created line string
   */
  public static LineString createLineString(Coordinate... coordinates){
    return jtsGeometryFactory.createLineString(coordinates);
  }

  /**
   * Based on the csv string construct a line string
   * 
   * @param value the values containing the x,y coordinates in the crs of this instance
   * @param ts    tuple separating string (which must be a a character)
   * @param cs    comma separating string (which must be a a character)
   * @return the LineString created from the String
   */
  public static LineString createLineStringFromCsvString(String value, String ts, String cs){
    if (ts.length() > 1) {
      throw new PlanItRunTimeException(
              "tuple separating string to create LineString is not a single character but %s", ts);
    }
    if(cs.length() > 1){
      throw new PlanItRunTimeException(
              "comma separating string to create LineString is not a single character but %s", cs);
    }
    return createLineString(value, ts.charAt(0), cs.charAt(0));
  }

  /**
   * Based on the line string construct a csv string
   * 
   * @param coordinates the values containing the x,y coordinates in the crs of this instance
   * @param ts       tuple separating string to use
   * @param cs       comma separating string to use
   * @param df       decinal formatter to format the decimals of the coordinates
   * @return the LineString created from the String
   */
  public static String createCsvStringFromCoordinates(
          Coordinate[] coordinates, Character ts, Character cs, DecimalFormat df) {

    StringBuilder csvStringBuilder = new StringBuilder();
    for (int index = 0, lastIndex = coordinates.length - 1; index < coordinates.length; ++index) {
      Coordinate coordinate = coordinates[index];
      csvStringBuilder.append(df.format(coordinate.x)).append(cs).append(df.format(coordinate.y));
      if (index == lastIndex) {
        break;
      }
      csvStringBuilder.append(ts);
    }
    return csvStringBuilder.toString();
  }

  /**
   * Create a multi line string from the passed in line strings
   *
   * @param lineStrings source
   * @return created multi line string
   */
  public static MultiLineString createMultiLineString(LineString... lineStrings){
    return jtsGeometryFactory.createMultiLineString(lineStrings);
  }

  /**
   * Create a multi point from the passed in points
   *
   * @param points source
   * @return created multi point, empty when no points are passed in
   */
  public static MultiPoint createMultiPoint(Point... points){
    return jtsGeometryFactory.createMultiPoint(points);
  }

  /**
   * Create an empty polygon geometry
   * 
   * @return polygon
   */
  public static Polygon createPolygon() {
    return jtsGeometryFactory.createPolygon();
  }

  /**
   * create a polygon based on the passed in 2d list of doubles
   * 
   * @param coordinateList2D to use
   * @return created polygon
   */
  public static Polygon create2DPolygon(List<Double> coordinateList2D) {
    return createPolygon(listTo2DCoordinates(coordinateList2D));
  }

  /**
   * create a polygon based on the passed exterior ring and interior ring "holes"
   *
   * @param exteriorRing to use
   * @param interiorRings to use
   * @return created polygon
   */
  public static Polygon createPolygonWithHoles(LinearRing exteriorRing, ArrayList<LinearRing> interiorRings) {
    return jtsGeometryFactory.createPolygon(exteriorRing,interiorRings.toArray(new LinearRing[0]));
  }

  /**
   * create a polygon based on the passed coordinate array
   * 
   * @param coords to use
   * @return created polygon
   */
  public static Polygon createPolygon(Coordinate[] coords) {
    return jtsGeometryFactory.createPolygon(jtsGeometryFactory.createLinearRing(coords));
  }

  /**
   * Create a polygon from its WKT, the standard text form of a geometry that JTS reads and writes, such as
   * {@code POLYGON ((1 1, 4 1, 4 3, 1 3, 1 1))}. JTS writes a polygon as WKT itself, through its {@code toText()}
   *
   * @param wkt of the polygon
   * @return created polygon
   * @throws IllegalArgumentException when the text is not WKT, or is the WKT of another geometry than a polygon
   */
  public static Polygon createPolygonFromWkt(String wkt) {
    Geometry geometry;
    try {
      geometry = new WKTReader(jtsGeometryFactory).read(wkt);
    } catch (ParseException e) {
      throw new IllegalArgumentException(String.format("Not the WKT of a polygon: %s", wkt), e);
    }
    if (!(geometry instanceof Polygon)) {
      throw new IllegalArgumentException(
          String.format("WKT of a %s, not of a polygon: %s", geometry.getGeometryType(), wkt));
    }
    return (Polygon) geometry;
  }

  /**
   * Create a multi-polygon based on the passed array of polygon components
   *
   * @param polygons array of pre-constructed JTS Polygon objects
   * @return created multi-polygon
   */
  public static MultiPolygon createMultiPolygon(Polygon[] polygons) {
    if (polygons == null || polygons.length == 0) {
      return jtsGeometryFactory.createMultiPolygon();
    }
    return jtsGeometryFactory.createMultiPolygon(polygons);
  }
  
  /**
   * create a polygon based on the bounding box
   * 
   * @param envelope to use
   * @return polygon geometry created
   */
  public static Polygon create2DPolygon(Envelope envelope) {
   Coordinate[] coordinates = 
       new Coordinate[] { 
           new Coordinate(envelope.getMinX(),envelope.getMinY()),
           new Coordinate(envelope.getMinX(),envelope.getMaxY()),
           new Coordinate(envelope.getMaxX(),envelope.getMaxY()),
           new Coordinate(envelope.getMaxX(),envelope.getMinY()),
           new Coordinate(envelope.getMinX(),envelope.getMinY()) /* repeat initial coordinate to close polygon*/
      };
   return createPolygon(coordinates);
  }

  /**
   * Computes the centroid of a polygon or multipolygon geometry. For a multipolygon it is the centroid of its polygon
   * with the largest area, so the point does not end up in the space between its separate parts.
   *
   * @param geometry the input zone geometry to inspect
   * @return the calculated centroid point, or null if the geometry is invalid or unsupported
   */
  public static Point extractPolygonCentre(Geometry geometry) {
    if (geometry == null || geometry.isEmpty()) {
      LOGGER.warning("Supplied geometry is null or empty, unable to compute centre location");
      return null;
    }

    // Direct polygon evaluation
    if (geometry instanceof Polygon) {
      return geometry.getCentroid();
    }

    // Complex multi-part polygon evaluation
    if (geometry instanceof MultiPolygon) {
      MultiPolygon multiPolygon = (MultiPolygon) geometry;

      Polygon largestPolygon = null;
      double maxArea = -1.0;

      // Scan through all sub-geometries to isolate the dominant component
      int numGeometries = multiPolygon.getNumGeometries();
      for (int i = 0; i < numGeometries; i++) {
        Polygon currentPolygon = (Polygon) multiPolygon.getGeometryN(i);
        double currentArea = currentPolygon.getArea();

        if (currentArea > maxArea) {
          maxArea = currentArea;
          largestPolygon = currentPolygon;
        }
      }

      // Return the center of mass belonging to the largest standalone region
      if (largestPolygon != null) {
        return largestPolygon.getCentroid();
      }
    }

    // Fallback error logging for line strings, points, or collection wrappers
    LOGGER.warning(String.format(
        "Unsupported geometry type encountered (%s). Centroid calculation requires a Polygon or MultiPolygon.",
        geometry.getGeometryType()));

    return null;
  }

  /**
   * The centre of a geometry: a point itself, the point halfway along an open line, the centroid of the area a closed
   * line encloses, the centre of a polygon as {@link #extractPolygonCentre(Geometry)} finds it, and the centroid of any
   * other geometry
   *
   * @param geometry to find the centre of
   * @return the centre, null when the geometry is null
   */
  public static Point extractCentre(Geometry geometry) {
    if (geometry == null || geometry instanceof Point) {
      return (Point) geometry;
    }
    if (geometry instanceof LineString) {
      var line = (LineString) geometry;
      if (line.isClosed() && line.getNumPoints() >= 4) {
        return line.getFactory().createPolygon(line.getCoordinates()).getCentroid();
      }
      return line.getFactory().createPoint(new LengthIndexedLine(line).extractPoint(line.getLength() / 2));
    }
    if (geometry instanceof Polygon || geometry instanceof MultiPolygon) {
      return extractPolygonCentre(geometry);
    }
    return geometry.getCentroid();
  }

  /**
   * Convert OpenGIS directPosition to JTS coordinates
   * 
   * @param positions List of GeoTools Position objects
   * @return coordinates array of JTS Coordinate objects
   */
  public static Coordinate[] directPositionsToCoordinates(List<Position> positions) {
    Coordinate[] coordinates = new Coordinate[positions.size()];
    for (int index = 0; index < coordinates.length; ++index) {
      coordinates[index] = createCoordinate(positions.get(index));
    }
    return coordinates;
  }

  /**
   * Create an array of coordinates based on a list of some type that can be interpreted as strings and converted to
   * doubles.
   * 
   * @param posList to extract coordinates from
   * @return coordinates array
   */
  public static Coordinate[] listTo2DCoordinates(List<?> posList) {
    int dimensions = 2;
    /* we parse as is, so we do not check for correct axis order (long/lat or lat/long for example) */
    Coordinate[] coordinates = new Coordinate[posList.size() / dimensions];

    int index = 0;
    while (index + dimensions - 1 < posList.size()) {
      coordinates[index / dimensions] =
              new Coordinate(
                      Double.parseDouble(posList.get(index).toString()),
                      Double.parseDouble(posList.get(index + 1).toString()));
      index += dimensions;
    }
    return coordinates;
  }

  /** copy the array and remove any null entries
   * 
   * @param coordArray to trim
   * @return copy without null entries
   */
  public static Coordinate[] copyWithoutNullEntries(final Coordinate[] coordArray) {
    Coordinate[] copy = new Coordinate[coordArray.length];
    int copyIndex=0;
    for(int index=0;index<copy.length;++index) {
      Coordinate currCoord = coordArray[index];
      if(currCoord!=null) {
        copy[copyIndex] = currCoord;
        ++copyIndex;        
      }
    }
    if(copyIndex > 0) {
      return Arrays.copyOf(copy, copyIndex);
    }
    return null;
  }  
  
  /** check if coord array is closed, i.e., first coordinate is the same as the last
   *  in 2D
   *  
   * @param coordArray to check
   * @return true when closed, false otherwise
   */
  public static boolean isClosed2D(Coordinate[] coordArray) {
    if(coordArray != null && coordArray.length>2) {
      return coordArray[0].equals2D(coordArray[coordArray.length-1]);
    }
    return false;
  }

  /** check if 2d flat coord array is closed, i.e., first coordinate is the same as the last
   *  in 2D
   *
   * @param coordList to check
   * @return true when closed, false otherwise
   */
  public static boolean isClosed2D(List<Double> coordList) {
    if (coordList != null && coordList.size() >= 6) {
      int size = coordList.size();

      return coordList.get(0).equals(coordList.get(size - 2)) &&
          coordList.get(1).equals(coordList.get(size - 1));
    }
    return false;
  }

  /** check if polygon (exterior and interior rings are closed, i.e., first coordinate is the same as the last
   *  in 2D
   *
   * @param polygon to check
   * @return true when closed, false otherwise
   */
  public static boolean isClosed2D(Polygon polygon) {
    if (!PlanitJtsUtils.isClosed2D(polygon.getExteriorRing().getCoordinates())) {
      return false;
    }

    // Check each interior ring (hole) independently using your method
    for (int j = 0; j < polygon.getNumInteriorRing(); j++) {
      var holeRing = polygon.getInteriorRingN(j);
      if (!PlanitJtsUtils.isClosed2D(holeRing.getCoordinates())) {
        return false;
      }
    }
    return true;
  }

  /** check if coord linked list is closed, i.e., first coordinate is the same as the last
   *  in 2D
   *
   * @param coordList to check
   * @return true when closed, false otherwise
   */
  public static boolean isClosed2D(LinkedList<Coordinate> coordList) {
    if(coordList != null && coordList.size()>2) {
      return coordList.getFirst().equals2D(coordList.getLast());
    }
    return false;
  }

  /**
   * Defensive make closed for raw 2d coordinate lists (X1, Y1, X2, Y2...).
   * Safely repairs floating-point rounding mismatches up to the configured tolerance threshold,
   * but flags true data errors that exceed it.
   *
   * @param coords The raw coordinate list.
   * @param toleranceEpsilon The maximum allowed gap distance to auto-close.
   * @return the closed coordinate list
   */
  public static List<Double> makeClosed2DWithinTolerance(List<Double> coords, double toleranceEpsilon) {
    if (coords == null || coords.size() < 6) {
      return coords;
    }

    int size = coords.size();
    double firstX = coords.get(0);
    double firstY = coords.get(1);
    double lastX = coords.get(size - 2);
    double lastY = coords.get(size - 1);

    double diffX = Math.abs(firstX - lastX);
    double diffY = Math.abs(firstY - lastY);

    if (diffX == 0.0 && diffY == 0.0) {
      return coords;
    }

    // Configurable rounding tolerance check
    if (diffX < toleranceEpsilon && diffY < toleranceEpsilon) {
      List<Double> closedList = new ArrayList<>(coords);
      closedList.set(size - 2, firstX);
      closedList.set(size - 1, firstY);
      return closedList;
    }

    LOGGER.warning(String.format("Not closed within tolerance of %.15f",toleranceEpsilon));
    return coords;
  }
  
  /** create a copy of the passed in coord array and close it by adding a new coordinate at the end that
   * matches the first. If the array is already closed, it is returned as is. If not eligible for closing,
   * run time exception is thrown.
   * 
   * @param coordArray to make closed if possible
   * @return closed array
   */
  public static Coordinate[] makeClosed2D(final Coordinate[] coordArray){
    if(coordArray!= null && coordArray.length >=2) {
      if(!isClosed2D(coordArray)) {
        Coordinate[] closedCoordArray = Arrays.copyOf(coordArray, coordArray.length+1);
        closedCoordArray[coordArray.length] = coordArray[0];
        return closedCoordArray;
      }
      return coordArray;
    }else {
      throw new PlanItRunTimeException("Cannot make passed in coordinates closed 2D");
    }
  }

  /** create a copy of the passed in flat 2d coord list and close it by adding a new coordinate at the end that
   * matches the first. If the array is already closed, it is returned as is. If not eligible for closing,
   * run time exception is thrown.
   *
   * @param coordList to make closed
   * @return closed list
   */
  public static List<Double> makeClosed2D(final List<Double> coordList) {
    if (coordList != null && coordList.size() >= 6) {
      if (!isClosed2D(coordList)) {
        List<Double> closedList = new ArrayList<>(coordList);

        closedList.add(coordList.get(0));
        closedList.add(coordList.get(1));
        return closedList;
      }
      return coordList;
    } else {
      throw new PlanItRunTimeException("Cannot make passed in flat coordinates closed 2D");
    }
  }

  /** create a copy of the passed in coord list and close it by adding a new coordinate at the end that matches the
   * first. If the list is already closed, it is returned as is. If not eligible for closing, exception is thrown.
   *
   * @param coordinateList to make closed if possible
   * @return closed version of original (copy + coord)
   */
  public static LinkedList<Coordinate> makeClosed2D(final LinkedList<Coordinate> coordinateList){
    if(coordinateList!= null && coordinateList.size() >=2) {
      if(!isClosed2D(coordinateList)) {
        var closedList = new LinkedList<>(coordinateList);
        closedList.addLast(closedList.getFirst().copy());
        return closedList;
      }
      return coordinateList;
    }else {
      throw new PlanItRunTimeException("Cannot make passed in coordinates list closed 2D");
    }
  }

  /** create a copy and close it by adding a new coordinate at the end of any exteroir or interior ring
   * that is not closed.
   *
   * @param polygon to make closed if possible
   * @return closed array
   */
  public static Polygon makeClosed2D(final Polygon polygon){
    boolean modified = false;

    var exteriorRing = polygon.getExteriorRing();
    var exteriorCoords = exteriorRing.getCoordinates();

    if (!PlanitJtsUtils.isClosed2D(exteriorCoords)) {
      exteriorCoords = PlanitJtsUtils.makeClosed2D(exteriorCoords);
      modified = true;
    }

    var polishedHoles = new ArrayList<LinearRing>();
    for (int j = 0; j < polygon.getNumInteriorRing(); j++) {
      var holeRing = polygon.getInteriorRingN(j);
      var holeCoords = holeRing.getCoordinates();

      if (!PlanitJtsUtils.isClosed2D(holeCoords)) {
        holeCoords = PlanitJtsUtils.makeClosed2D(holeCoords);
        modified = true;

        // Rebuild the individual hole ring using the closed coordinates
        var tempHolePoly = PlanitJtsUtils.createPolygon(holeCoords);
        polishedHoles.add(tempHolePoly.getExteriorRing());
      } else {
        polishedHoles.add(holeRing);
      }
    }

    if (!modified) {
      return polygon;
    }

    if (polishedHoles.isEmpty()) {
      return PlanitJtsUtils.createPolygon(exteriorCoords);
    } else {
      var cleanShellPoly = PlanitJtsUtils.createPolygon(exteriorCoords);
      return PlanitJtsUtils.createPolygonWithHoles(cleanShellPoly.getExteriorRing(), polishedHoles);
    }
  }

  /**
   * Remove all coordinates in the line string up to but not including the first occurrence of the passed in position.
   * In case the position cannot be found, an exception will be thrown
   * 
   * @param position to use
   * @param geometry linestring
   * @return the line string created
   */
  public static LineString createCopyWithoutCoordinatesBefore(Point position, LineString geometry){
    Optional<Integer> offset = findFirstCoordinatePosition(position.getCoordinate(), geometry, Precision.EPSILON_0);

    if (offset.isEmpty()) {
      throw new PlanItRunTimeException(
              "Point (%s) does not exist on line string (%s), unable to create copy from this location",
              position.toString(), geometry.toString());
    }

    Coordinate[] coordinates = copyCoordinatesFrom(offset.get(), geometry);
    if(coordinates.length == 1) {
      throw new PlanItRunTimeException("Linestring (%s) without coordinates before %s results in single " +
              "coordinate, unable to create linestring", geometry.toString(), position.toString());
    }

    return createLineString(coordinates);
  }

  /**
   * Remove all coordinates in the line string up to but not including the passed in index.
   * 
   * @param startIndex start index
   * @param geometry   to apply to
   * @return the line string created
   */
  public static LineString createCopyWithoutCoordinatesBefore(
          int startIndex, LineString geometry) {

    if (startIndex >= geometry.getNumPoints() || startIndex < 0) {
      throw new PlanItRunTimeException("Invalid start index for extracting coordinates from line string geometry");
    }
    return createLineString(copyCoordinatesFrom(startIndex, geometry));
  }

  /**
   * Remove all coordinates in the line string after but not including the passed in position. In case the position
   * cannot be found, an exception will be thrown
   * 
   * @param position first location of this position in geometry is the last entry in the copied geometry
   * @param geometry line string
   * @return copy of the line string without indicated coordinates
   */
  public static LineString createCopyWithoutCoordinatesAfter(Point position, LineString geometry){
    Optional<Integer> offset = findFirstCoordinatePosition(position.getCoordinate(), geometry, Precision.EPSILON_0);

    if (offset.isEmpty()) {
      throw new PlanItRunTimeException("Point (%s) does not exist on line string %s, " +
              "unable to create copy from this location", position.toString(), geometry.toString());
    }

    Coordinate[] coordinates = copyCoordinatesUpToNotIncluding(offset.get() + 1, geometry);
    return createLineString(coordinates);
  }

  /**
   * Remove all coordinates in the line string after but not including the passed in index.
   * 
   * @param endIndex last index to keep, after is removed
   * @param geometry to apply to
   * @return the line string created
   */
  public static LineString createCopyWithoutCoordinatesAfter(int endIndex, LineString geometry){
    if (geometry == null) {
      return null;
    }

    if (endIndex >= geometry.getNumPoints() || endIndex < 0) {
      throw new PlanItRunTimeException("Invalid end index for extracting coordinates from line string geometry");
    }
    return createLineString(copyCoordinatesUpToNotIncluding(endIndex + 1, geometry));
  }

  /**
   * create an identical copy, except that any adjacent duplicate coordinates in the line string are removed
   * 
   * @param geometry to remove duplicate coordinates from
   * @return geometry copy without duplicates
   */
  public static LineString createCopyWithoutAdjacentDuplicateCoordinates(LineString geometry) {
    if (geometry == null) {
      return null;
    }

    ArrayList<Coordinate> coordinateList = new ArrayList<>(geometry.getNumPoints());
    int numCoordinates = geometry.getNumPoints();
    int index = 0;
    int nextIndex = index + 1;
    for (; index < numCoordinates; ++index, ++nextIndex) {
      Coordinate coordinate = geometry.getCoordinateN(index);
      boolean isAdjacentDuplicate = false;
      if (nextIndex < numCoordinates) {
        Coordinate adjacentCoordinate = geometry.getCoordinateN(index + 1);
        isAdjacentDuplicate = coordinate.equals2D(adjacentCoordinate);
      }
      if (!isAdjacentDuplicate) {
        coordinateList.add(coordinate);
      }
    }
    return jtsGeometryFactory.createLineString(coordinateList.toArray(Coordinate[]::new));
  }
  
  /**
   * find first position where the coordinate resides on the geometry.
   * 
   * @param coordinateToLocate the one to locate
   * @param offset             start searching from offset position
   * @param geometry           to locate from
   * @param tolerance the tolerance allowed
   * @return the position if present
   */
  public static Optional<Integer> findFirstCoordinatePosition(
          Coordinate coordinateToLocate, int offset, LineString geometry, double tolerance) {

    if (geometry == null || coordinateToLocate == null) {
      return Optional.empty();
    }

    int numCoordinates = geometry.getNumPoints();
    for (int index = offset; index < numCoordinates; ++index) {
      Coordinate coordinate = geometry.getCoordinateN(index);
      if (coordinate.equals2D(coordinateToLocate, tolerance)) {
        return Optional.of(index);
      }
    }
    return Optional.empty();
  }

  /**
   * find first position where the coordinate resides on the geometry.
   * 
   * @param coordinateToLocate the one to locate
   * @param geometry           to locate from
   * @param tolerance the tolerance allowed
   * @return the position if present
   */
  public static Optional<Integer> findFirstCoordinatePosition(
          Coordinate coordinateToLocate, LineString geometry, double tolerance) {

    final int offset = 0;
    return findFirstCoordinatePosition(coordinateToLocate, offset, geometry, tolerance);
  }

  /**
   * copy the coordinates in the line string starting at the given offset (included)
   *
   * @param offset   to start at
   * @param geometry to copy from
   * @return coordinate array, empty when offset is out of bounds
   */
  public static Coordinate[] copyCoordinatesFrom(int offset, LineString geometry){
    return copyCoordinatesFromUpToNotIncluding(offset, geometry.getNumPoints(), geometry);
  }

  /**
   * copy the coordinates in the line string up to the given position, which is not included
   *
   * @param untilPoint to stop (not included)
   * @param geometry   to copy from
   * @return coordinate array, empty when untilPoint is out of bounds
   */
  public static Coordinate[] copyCoordinatesUpToNotIncluding(int untilPoint, LineString geometry){
    return copyCoordinatesFromUpToNotIncluding(0, untilPoint, geometry);
  }

  /**
   * copy the coordinates in the line string from the offset (included) up to the given position (not included)
   *
   * @param offset     to start at (included)
   * @param untilPoint to end with (not included)
   * @param geometry   to copy from
   * @return coordinate array, empty when offset or untilPoint is out of bounds
   */
  public static Coordinate[] copyCoordinatesFromUpToNotIncluding(int offset, int untilPoint, LineString geometry){
    PlanItRunTimeException.throwIfNull(geometry, "Provided geometry to copy coordinates from is null");

    int numCoordinates = geometry.getNumPoints();
    if (offset < 0 || offset > untilPoint || untilPoint > numCoordinates) {
      LOGGER.severe("unable to extract coordinates from line string, offset is " +
              "larger than final point, and/or final point exceeds number of coordinates in geometry");
      return new Coordinate[0];
    }

    Coordinate[] coordinates = new Coordinate[untilPoint - offset];
    for (int index = offset; index < untilPoint; ++index) {
      Coordinate coordinate = geometry.getCoordinateN(index);
      coordinates[index - offset] = coordinate;
    }

    return coordinates;
  }

  /**
   * concatenate the passed in geometries (lines strings) by simply copying all the coordinates in order and create a
   * new line string from these points
   * 
   * @param geometries to concatenate
   * @return created concatenated linesString
   */
  public static LineString concatenate(LineString... geometries) {
    MultiLineString theMultiLineString = jtsGeometryFactory.createMultiLineString(geometries);
    return jtsGeometryFactory.createLineString(theMultiLineString.getCoordinates());
  }

  /**
   * Cast a JTS MultiLineString with a single entry into a JTS LineString instance if valid
   * 
   * @param jtsMultiLineString JTS MultiLineString input object
   * @return jts LineString output object
   * @throws PlanItException thrown if there is an error in casting
   */
  public static LineString convertToLineString(MultiLineString jtsMultiLineString) throws PlanItException {
    PlanItException.throwIf(((MultiLineString) jtsMultiLineString).getNumGeometries() > 1,
            "MultiLineString contains multiple LineStrings");
    return (LineString) jtsMultiLineString.getGeometryN(0);
  }

  /** split a line string into two line strings at a given location along the original geometry. the resulting
   * linestrings have the split location in common
   * 
   * @param geometry to split
   * @param splitLocation where to split
   * @return line string pair, first from start to split location, second from split location to end
   */
  public static Pair<LineString, LineString> splitLineString(LineString geometry, LinearLocation splitLocation) {

    LocationIndexedLine locIndexedLine = new LocationIndexedLine(geometry);
    LineString geometryStartToLinearLocation=
            (LineString)locIndexedLine.extractLine(locIndexedLine.getStartIndex(), splitLocation);
    LineString geometryLinearLocationToEnd = null;
    if(!splitLocation.isEndpoint(geometry)) {
      geometryLinearLocationToEnd =
              (LineString) locIndexedLine.extractLine(splitLocation, locIndexedLine.getEndIndex());
    }
    return Pair.of(geometryStartToLinearLocation, geometryLinearLocationToEnd);
  }

  /**
   * Merge two line strings that are expected to have at least one point in common. When only one is given, a copy of
   * it is returned. When neither is given, or the two have no point in common, null is returned
   *
   * @param first line string
   * @param second line string
   * @return merged line string, a copy of the only one given, or null
   */
  public static LineString mergeLineStrings(LineString first, LineString second) {
    if(first == null && second == null) {
      return null;
    }else if(first == null) {
      return (LineString) second.copy();
    }else if(second == null){
      return (LineString) first.copy();
    }

    /* register */
    LineMerger lineMerger = new LineMerger();
    lineMerger.add(first);
    lineMerger.add(second);
    /* merge, without a point in common the two stay apart and there is no single merged line string */
    var merged = lineMerger.getMergedLineStrings();
    if(merged == null || merged.size() != 1) {
      return null;
    }
    return (LineString) merged.iterator().next();
  }

  /** Using the normalised sign of the determinant of line AB and AM we determine if coordM resides left of the line
   * segment AB
   * 
   * @param coordM to check if left of AB
   * @param coordA A coord of AB
   * @param coordB B coord of AB
   * @return true when M is left of AB 
   */
  public static boolean isCoordinateLeftOf(Coordinate coordM, Coordinate coordA, Coordinate coordB) {
    /* use the RobustDeterminant feature of JTS */
    return RobustDeterminant.orientationIndex( coordA, coordB, coordM) == 1;
  }
  
  /** Using the normalised sign of the determinant of line AB and AM we determine if coordM resides right of the line
   * segment AB
   * 
   * @param coordM to check if right of AB
   * @param coordA A coord of AB
   * @param coordB B coord of AB
   * @return true when M is right of AB
   */
  public static boolean isCoordinateRightOf(Coordinate coordM, Coordinate coordA, Coordinate coordB) {
    /* use the RobustDeterminant feature of JTS */
    return RobustDeterminant.orientationIndex( coordA, coordB, coordM) == -1;
  }

  /** collect the index of the given coordinate from the array
   * @param coordinate to collect index for
   * @param coordinates to collect from
   * @return index, -1 if nto found
   */
  public static int getCoordinateIndexOf(Coordinate coordinate, Coordinate[] coordinates) {
    for(int coordinateIndex = 0; coordinateIndex <= coordinates.length-1; ++coordinateIndex) {
      Point internalPoint = createPoint(coordinates[coordinateIndex]);
      if(internalPoint.getCoordinate().equals2D(coordinate)) {
        return coordinateIndex;
      }
    }
    return -1;
  }


  /**
   * Compute the minimum difference to get from one angle to another in either direction between the given two angles
   * (0-360)
   *
   * @param angleDegrees1 first angle in degrees
   * @param angleDegrees2 second angle in degrees
   * @return the found angle
   */
  public static double minDiffAngleInDegrees(double angleDegrees1, double angleDegrees2) {
    return Angle.toDegrees(Angle.diff(
            Angle.normalize(Angle.toRadians(angleDegrees1)),
            Angle.normalize(Angle.toRadians(angleDegrees2))));
  }

  /**
   * Compute the minimum angle between the axes of the given two angles (0-360): 0 when they are the same or opposite,
   * 90 when they are at right angles
   *
   * @param angleDegrees1 first angle in degrees
   * @param angleDegrees2 second angle in degrees
   * @return the found angle, from 0 to 90 degrees
   */
  public static double minDiffAxisAngleInDegrees(double angleDegrees1, double angleDegrees2) {
    double minDiffAngleDegrees = minDiffAngleInDegrees(angleDegrees1, angleDegrees2);
    return Math.min(minDiffAngleDegrees, 180 - minDiffAngleDegrees);
  }

  /**
   * Convert to doubles
   *
   * @param coordinates to convert
   * @param reverseXAndY revert x and y
   * @return double array
   */
  public static double[] convertToOrdinates(Coordinate[] coordinates, boolean reverseXAndY) {

    double[] resultOrdinates = new double[coordinates.length*2];
    int ordinateIndex = 0;
    try {
      for (int index = 0; index < coordinates.length; ++index, ++ordinateIndex) {
        var currCoord = coordinates[index];
        if (!reverseXAndY) {
          resultOrdinates[ordinateIndex] = currCoord.x;
          resultOrdinates[++ordinateIndex] = currCoord.y;
        } else {
          resultOrdinates[ordinateIndex] = currCoord.y;
          resultOrdinates[++ordinateIndex] = currCoord.x;
        }
      }
    }catch (Exception e) {
    }
    return resultOrdinates;
  }

  /**
   * Add coord array contiguously in correct order to either the front or back of current contiguous coords by checking
   * shared start/end nodes and if needed reverse adding to front or back depending on match found. the shared
   * coordinate is not added to avoid duplicates in result
   *
   * @param contiguousCoords to add to
   * @param coordArrayToAdd to add to contiguous coords
   * @return true if success, false otherwise
   */
  public static boolean addCoordsContiguous(
          final Deque<Coordinate> contiguousCoords, final Coordinate[] coordArrayToAdd) {

    var currFirstCoord = coordArrayToAdd[0];
    var currLastCoord = coordArrayToAdd[coordArrayToAdd.length-1];
    var contiguousFirstCoord = contiguousCoords.getFirst();
    var contiguousLastCoord = contiguousCoords.getLast();

    Boolean reverseAdd = null;
    Boolean addFront = null;
    if(currFirstCoord.equals2D(contiguousFirstCoord)){
      addFront = true;
      reverseAdd = false;
    }else if(currFirstCoord.equals2D(contiguousLastCoord)){
      reverseAdd = false;
      addFront = false;
    }else if(currLastCoord.equals2D(contiguousLastCoord)){
      reverseAdd = true;
      addFront = false;
    }else if(currLastCoord.equals2D(contiguousFirstCoord)){
      reverseAdd = true;
      addFront = true;
    }

    if(reverseAdd==null || addFront==null){
      return false;
    }

    Consumer<Coordinate> applyInsert = addFront ? contiguousCoords::push : contiguousCoords::add;
    // start at correct location and skip shared coord
    int index = reverseAdd ? coordArrayToAdd.length-2: 1;
    while(true){
      applyInsert.accept(coordArrayToAdd[index]);
      if(reverseAdd) {
        --index;
        if(index < 0 ){
          break;
        }
      }else{
        ++index;
        if(index >= coordArrayToAdd.length){
          break;
        }
      }
    }
    return true;
  }

}
