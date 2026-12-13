package org.goplanit.utils.service.routed;

import org.goplanit.utils.network.layer.physical.LinkSegment;
import org.goplanit.utils.network.layer.service.ServiceLegSegment;

import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Interface to reflect one or more similar routed service trips by providing information on their route legs and
 * schedule/frequencies.
 * <p>
 * A routed service holds its trips here, timetabled or by frequency, so what is asked about all trips of one service,
 * such as the legs they use or where they end, is answered in one place for both kinds of trip.
 * </p>
 *
 * @author markr
 *
 */
public interface RoutedServiceTripInfo {

  /**
   * Shallow clone trip info
   * @return shallow clone
   */
  public abstract RoutedServiceTripInfo shallowClone();

  /**
   * Deep clone trip info
   * @return deep clone
   */
  public abstract RoutedServiceTripInfo deepClone();

  /**
   * Trips for a service can be frequency or schedule based, or have both. Via this method we collect only the frequency
   * based trips
   *
   * @return frequency based trips of the service
   */
  public abstract RoutedTripsFrequency getFrequencyBasedTrips();

  /**
   * Trips for a service can be frequency or schedule based, or have both. Via this method we collect only the schedule
   * based trips
   *
   * @return schedule based trips of the service
   */
  public abstract RoutedTripsSchedule getScheduleBasedTrips();

  /**
   * Verify if any frequency based trips exists
   * 
   * @return true when present, false otherwise
   */
  public default boolean hasFrequencyBasedTrips() {
    return getFrequencyBasedTrips() != null && !getFrequencyBasedTrips().isEmpty();
  }

  /**
   * Verify if any schedule based trips exists
   * 
   * @return True when present, false otherwise
   */
  public default boolean hasScheduleBasedTrips() {
    return getScheduleBasedTrips() != null && !getScheduleBasedTrips().isEmpty();
  }

  /**
   * Remove all registered frequency and schedule based trips
   */
  public abstract void reset();

  /**
   * Verify if any trips exist as either scheduled or frequency based
   *
   * @return true when present, false otherwise
   */
  public default boolean hasAnyTrips(){
    return hasScheduleBasedTrips() || hasFrequencyBasedTrips();
  }

  /**
   * Provide a stream of all service leg segments touched by this routed service
   *
   * @return service leg segments touched by this routed service
   */
  public default Stream<ServiceLegSegment> streamLegSegments(){
    return streamLegSegments(trip -> true);
  }

  /**
   * Provide a stream of the service leg segments touched by the trips of this routed service the filter keeps, the
   * timetabled trips first, then those by frequency
   * <p>
   * For example, {@code trip -> trip instanceof RoutedTripSchedule} gives the leg segments of the timetabled trips
   * only. A leg segment used by several trips comes once per trip.
   * </p>
   *
   * @param tripFilter true for a trip, timetabled or by frequency, whose leg segments are included
   * @return service leg segments touched by the trips kept
   */
  public default Stream<ServiceLegSegment> streamLegSegments(Predicate<? super RoutedTrip> tripFilter){
    var scheduleStream = getScheduleBasedTrips().stream()
        .filter(tripFilter)
        .flatMap(ts -> ts.streamRelativeLegTimings())
        .map(rlt -> rlt.getParentLegSegment());
    var freqStream = getFrequencyBasedTrips().stream()
        .filter(tripFilter)
        .flatMap(ft -> ft.streamLegSegments());
    return Stream.concat(scheduleStream,freqStream);
  }

  /**
   * Collect the link segments the trips of this service end on: for each trip, timetabled or by frequency, the last
   * link segment of its last leg, the one along which it arrives at its last stop
   * <p>
   * For example, the trains of a line that ends at a terminus arrive there along one track. A train starting a trip of
   * the same line from that stop most likely came in as one of them, so this tells which way it faces before it
   * leaves.
   * </p>
   *
   * @return the link segments the trips of this service end on, empty when it has no trips, created on the fly
   */
  public default Set<LinkSegment> collectLinkSegmentsTripsEndOn() {
    var lastLegsOfTimetabledTrips = !hasScheduleBasedTrips() ? Stream.<ServiceLegSegment>empty() :
        getScheduleBasedTrips().stream()
            .filter(RoutedTripSchedule::hasRelativeLegTimings)
            .map(trip -> trip.getLastRelativeLegTiming().getParentLegSegment());
    var lastLegsOfFrequencyTrips = !hasFrequencyBasedTrips() ? Stream.<ServiceLegSegment>empty() :
        getFrequencyBasedTrips().stream()
            .filter(RoutedTripFrequency::hasLegSegments)
            .map(RoutedTripFrequency::getLastLegSegment);
    return Stream.concat(lastLegsOfTimetabledTrips, lastLegsOfFrequencyTrips)
        .filter(lastLeg -> lastLeg != null && lastLeg.hasPhysicalParentSegments())
        .map(ServiceLegSegment::getLastPhysicalLinkSegment)
        .collect(Collectors.toSet());
  }
}
