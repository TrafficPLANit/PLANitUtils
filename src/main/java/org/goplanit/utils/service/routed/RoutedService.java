package org.goplanit.utils.service.routed;

import org.goplanit.utils.csv.CsvUtils;
import org.goplanit.utils.geo.PlanitJtsUtils;
import org.goplanit.utils.id.ExternalIdAble;
import org.goplanit.utils.id.ManagedId;
import org.goplanit.utils.misc.StringUtils;
import org.goplanit.utils.mode.Mode;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.MultiLineString;

import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Interface to reflect a routed service. A routed service reflects a route on a service network comprising of one or
 * more legs. A leg comprises one or more physical links on an underlying physical network.
 * <p>
 * It is what a traveller knows a public transport route by, a name such as 370 with a name description such as
 * "Balmain to Coogee", together with the trips run on it, each by a schedule or by a frequency. The trips give the
 * departures an assignment or a simulation needs, and the legs they use give the path each takes through the physical
 * network. A routed service has one mode, so a bus route and a tram route between the same stops are two routed
 * services.
 * </p>
 *
 * @author markr
 *
 */
public interface RoutedService extends ManagedId, ExternalIdAble {

  /** id class for generating ids */
  public static final Class<RoutedService> ROUTED_SERVICE_ID_CLASS = RoutedService.class;

  /**
   * {@inheritDoc}
   */
  @Override
  public default Class<RoutedService> getIdClass() {
    return ROUTED_SERVICE_ID_CLASS;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract RoutedService shallowClone();

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract RoutedService deepClone();

  /**
   * Name of the service, can be a number. Shortest visual (user) identifier for the service
   * 
   * @return name
   */
  public abstract String getName();

  /**
   * Verify if routed service has a name
   * @return true when present and non-empty, false otherwise
   */
  public default boolean hasName(){
    return !StringUtils.isNullOrBlank(getName());
  }

  /**
   * Name of the service, can be a number. Shortest visual (user) identifier for the service
   * 
   * @param name to use
   */
  public abstract void setName(String name);

  /**
   * Description of the name of the service, usually a short elaboration in addition to the name (number), for example
   * for a bus the name could be 370 and the nameDescription "Balmain to Coogee"
   *
   * @return nameDescription
   */
  public abstract String getNameDescription();

  /**
   * Verify if routed service has a name description
   * @return true when present and non-empty, false otherwise
   */
  public default boolean hasNameDescription(){
    return !StringUtils.isNullOrBlank(getNameDescription());
  }

  /**
   * Description of the name of the service, usually a short elaboration in addition to the name (number), for example
   * for a bus the name could be 370 and the nameDescription "Balmain to Coogee"
   *
   * @param nameDescription to use
   */
  public abstract void setNameDescription(String nameDescription);

  /**
   * Collect the name and name description joined by a comma, as CSV writes them: the name description always in double
   * quotes, the name only when it holds a comma, a double quote or a line break, a double quote inside either doubled,
   * and null in place of a missing one, such as {@code 431,"City Martin Place to Glebe Point"},
   * {@code null,"Melbourne - Echuca/Moama Via Bendigo or Heathcote"} or {@code 301 Standby Bus,null}.
   * <p>
   * It is the one label naming a routed service in full, for an output holding a single name per service, such as a
   * MATSim transit line. The name alone does not tell apart services sharing it, such as the two bus routes 431 of the
   * Sydney feed, and some services have only a name description, while the two joined read the same whatever the name
   * description holds and tell those services apart.
   * </p>
   *
   * @return name and name description joined by a comma
   */
  public default String getNameAndNameDescription() {
    final String separator = ",";
    final String missing = "null";
    String name = hasName() ? CsvUtils.encloseInDoubleQuotesIfNeeded(getName(), separator) : missing;
    String nameDescription =
        hasNameDescription() ? CsvUtils.encloseInDoubleQuotesEscapingDoubleQuotes(getNameDescription()) : missing;
    return name + separator + nameDescription;
  }

  /**
   * Description of the service, longer (if at all) and contextual not meant for end user in reality
   * 
   * @return serviceDescription
   */
  public abstract String getServiceDescription();

  /**
   * Verify if routed service has a service description
   * @return true when present and non-empty, false otherwise
   */
  public default boolean hasServiceDescription(){
    return !StringUtils.isNullOrBlank(getServiceDescription());
  }

  /**
   * Description of the service, longer (if at all) and contextual not meant for end user in reality
   * 
   * @param serviceDescription to use
   */
  public abstract void setServiceDescription(String serviceDescription);

  /**
   * Access to the trips available for this service
   * 
   * @return known routed service trips
   */
  public abstract RoutedServiceTripInfo getTripInfo();

  /**
   * Access to the mode this routed service utilises
   *
   * @return mode for this routed service
   */
  public abstract Mode getMode();

  /**
   * Construct combined geometry across all serviced trips
   *
   * @param includeScheduledTrips when true consider scheduled trips, false do not
   * @param includeFrequencyBasedTrips when true consider frequency based trips, false do not
   * @return combined geometry of all service leg segments used by the service
   */
  public default MultiLineString extractGeometry(boolean includeScheduledTrips, boolean includeFrequencyBasedTrips){
    var scheduleTrips = getTripInfo().getScheduleBasedTrips();

    var scheduledLegSegmentStream = scheduleTrips.stream().flatMap( srt -> srt.getRelativeLegTimingsAsStream()).map(
        rlt -> rlt.getParentLegSegment());
    var frequencyTripLegSegmentStream =
        getTripInfo().getFrequencyBasedTrips().stream().flatMap(frt -> frt.getLegSegmentsAsStream());

    /* all unique leg segments */
    var allLegSegmentStream = Stream.concat(includeScheduledTrips ? scheduledLegSegmentStream : Stream.empty(),
        includeFrequencyBasedTrips ?frequencyTripLegSegmentStream : Stream.empty()).distinct();

    var legSegmentsAsLineStrings =
        allLegSegmentStream.map( ls -> ls.getGeometry()).collect(Collectors.toCollection(TreeSet::new));
    return PlanitJtsUtils.createMultiLineString(
        legSegmentsAsLineStrings.toArray(new LineString[legSegmentsAsLineStrings.size()]));
  }
}
