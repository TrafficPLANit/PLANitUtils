package org.goplanit.utils.service.routed;

import org.goplanit.utils.id.ManagedIdEntities;
import org.goplanit.utils.mode.Mode;
import org.goplanit.utils.network.layer.physical.LinkSegment;
import org.goplanit.utils.network.layer.service.ServiceLegSegment;
import org.goplanit.utils.zoning.Zones;

import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

/**
 * Interface for wrapper container class around RoutedModeServices for a particular mode. This container is used to
 * store instances of a routed service for a given mode
 * <p>
 * A routed services layer holds its services per mode, as most uses take one mode at a time: a writer writing the
 * transit lines of a mode, or a question about all services of a mode together, such as which link segments their
 * trips use.
 * </p>
 *
 * @author markr
 *
 */
public interface RoutedModeServices extends ManagedIdEntities<RoutedService> {

  /**
   * The supported mode for the routed services registered
   * 
   * @return supported mode
   */
  public abstract Mode getMode();

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract RoutedModeServices shallowClone();

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract RoutedModeServices deepClone();

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract RoutedModeServices deepCloneWithMapping(BiConsumer<RoutedService, RoutedService> mapper);

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract RoutedServiceFactory getFactory();

  /**
   * Collect the link segments the trips of these services use: every link segment of the network that any of their
   * trips runs along, timetabled or by frequency
   * <p>
   * This is the track, road or water that this mode's services actually run on. Anything else, such as the sidings
   * beyond the platforms at the end of a train line, is not in it, as no trip goes there. It tells, for example, along
   * which track a train can arrive at a stop: the model has no trains running empty, so a train only arrives along
   * track that trips use.
   * </p>
   *
   * @return the link segments the trips of these services use, empty when they have no trips, constructed on the fly
   */
  public default Set<LinkSegment> collectLinkSegmentsUsedByTrips() {
    return stream()
        .flatMap(service -> service.getTripInfo().streamLegSegments())
        .filter(ServiceLegSegment::hasPhysicalParentSegments)
        .<LinkSegment>flatMap(legSegment -> legSegment.getPhysicalParentSegments().stream())
        .collect(Collectors.toSet());
  }

}
