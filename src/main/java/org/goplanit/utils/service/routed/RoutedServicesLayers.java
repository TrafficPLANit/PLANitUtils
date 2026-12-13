package org.goplanit.utils.service.routed;

import org.goplanit.utils.containers.ListUtils;
import org.goplanit.utils.id.IdAbleUtils;
import org.goplanit.utils.id.ManagedIdEntities;
import org.goplanit.utils.mode.Mode;
import org.goplanit.utils.network.layer.service.ServiceLegSegment;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Interface for wrapper container class around RoutedServiceLayer instances. This container is used to categorise the
 * entires in RoutedServices by their parent network layers.
 * 
 * @author markr
 *
 */
public interface RoutedServicesLayers extends ManagedIdEntities<RoutedServicesLayer> {

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract RoutedServicesLayers shallowClone();

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract RoutedServicesLayers deepClone();

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract RoutedServicesLayers deepCloneWithMapping(
      BiConsumer<RoutedServicesLayer, RoutedServicesLayer> mapper);

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract RoutedServicesLayerFactory getFactory();

  /**
   * Check if each layer itself is empty
   *
   * @return true when all empty false otherwise
   */
  public default boolean isEachLayerEmpty() {
    boolean eachLayerEmpty = true;
    for (var layer : this) {
      if (!layer.isEmpty()) {
        eachLayerEmpty = false;
        break;
      }
    }
    return eachLayerEmpty;
  }

  /**
   * Index the layers by each mode their parent layer supports
   *
   * @return layers by mode
   */
  public default Map<Mode, RoutedServicesLayer> indexLayersByMode() {
    Map<Mode, RoutedServicesLayer> indexedByMode = new HashMap<>();
    forEach( rsLayer ->
        rsLayer.getParentLayer().getSupportedModes().forEach(
            supportedMode -> indexedByMode.put(supportedMode, rsLayer)));
    return indexedByMode;
  }

  /**
   * Stream the routed services of every mode in every layer
   *
   * @return the routed services
   */
  public default Stream<RoutedService> streamServices() {
    return stream().flatMap(RoutedServicesLayer::streamServices);
  }

  /**
   * The distinct leg segment sequences of the scheduled trips of each routed service of a mode meeting the given
   * condition, each once per service, whatever its number of trips: a service's trips passing the same stops give one,
   * its two directions or an express and an all stops pattern give one each, see
   * {@link RoutedTripsSchedule#groupByServiceLegSegments()}. They come sorted by the ids of their leg segments, so a
   * run gives them in the same order every time
   *
   * @param modeCondition the modes of the services to take
   * @return the leg segment sequences
   */
  public default List<List<ServiceLegSegment>> findDistinctLegSegmentSequences(Predicate<Mode> modeCondition) {
    return streamServices()
        .filter(service -> modeCondition.test(service.getMode()))
        .flatMap(service -> service.getTripInfo().getScheduleBasedTrips().groupByServiceLegSegments().keySet().stream())
        .sorted((one, other) -> ListUtils.compareEntryByEntry(one, other, IdAbleUtils.byId()))
        .collect(Collectors.toList());
  }

}
