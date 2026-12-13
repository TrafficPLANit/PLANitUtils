package org.goplanit.utils.network.virtual;

import org.goplanit.utils.graph.GraphEntityDeepCopyMapper;
import org.goplanit.utils.graph.directed.DirectedVertex;
import org.goplanit.utils.id.ManagedIdDeepCopyMapper;
import org.goplanit.utils.id.ManagedIdEntities;
import org.goplanit.utils.network.layer.UntypedDirectedGraphLayer;
import org.goplanit.utils.graph.directed.BannedTurn;
import org.goplanit.utils.graph.directed.BannedTurns;
import org.goplanit.utils.network.virtual.graph.ConnectoidDirectedEdge;
import org.goplanit.utils.network.virtual.physical.ConnectoidSegment;

/**
 * Virtual network layer consisting of vertices (centroids vertices), connectoid edges and connectoid segments
 *
 * @author markr
 * @param <V> type of vertex
 * @param <E> type of connectoid edge
 * @param <ES> type of connectoid segment
 */
public interface UntypedVirtualLayer<
        V extends DirectedVertex,
        E extends ConnectoidDirectedEdge,
        ES extends ConnectoidSegment> extends UntypedDirectedGraphLayer<V, E, ES> {

  /**
   * Access to connectoid segments
   *
   * @return connectoidSegments
   */
  public abstract ManagedIdEntities<ES> getConnectoidSegments();

  /**
   * Access to connectoid edges
   *
   * @return connectoidEdges
   */
  public abstract ManagedIdEntities<E> getConnectoidLinks();

  /**
   * Access virtual network vertices
   *
   * @return connectoidEdges
   */
  public abstract ManagedIdEntities<V> getVertices();

  /**
   * Access each banned turn on the virtual network.
   *
   * @return banned turns
   */
  public abstract BannedTurns getBannedTurns();

  /**
   * Recreate the ids for all registered entities with or without resetting, this includes child managed ids, i.e.,
   * nested managedIdentities containers if so indicated
   *
   * @param resetManagedIdClass when true we reset the managedId's counter to zero (via its id class) before
   *                            recreating the ids, otherwise we simply recreate the managed id by
   *                            starting with the next available id without resetting
   */
  public default void recreateManagedIds(boolean resetManagedIdClass){
    getConnectoidSegments().recreateIds(resetManagedIdClass);
    getConnectoidLinks().recreateIds(resetManagedIdClass);
    getVertices().recreateIds(resetManagedIdClass);
    getBannedTurns().recreateIds(resetManagedIdClass);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract UntypedVirtualLayer<V,E,ES> shallowClone();

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract UntypedVirtualLayer<V,E,ES> deepClone();

  /**
   * Perform a deep clone where mappings between original and copy are captured in the two provided mappers
   *
   * @param connectoidLinkMapper to use for tracking mapping between original and copied entity (may be null)
   * @param connectoidSegmentMapper to use for tracking mapping between original and copied entity (may be null)
   * @param vertexMapper to use for tracking mapping between original and copied entity (may be null)
   * @param bannedTurnMapper to apply in case of deep copy to each original to copy combination
   *                       (when provided, may be null)
   * @return deep copy
   */
  public UntypedVirtualLayer<V,E,ES> deepCloneWithMapping(
          GraphEntityDeepCopyMapper<E> connectoidLinkMapper,
          GraphEntityDeepCopyMapper<ES> connectoidSegmentMapper,
          GraphEntityDeepCopyMapper<V> vertexMapper,
          ManagedIdDeepCopyMapper<BannedTurn> bannedTurnMapper);

  /**
   * Clear the entire layer from vertices, edges, and segments
   */
  public default void clear(){
    getVertices().clear();
    getConnectoidLinks().clear();
    getConnectoidSegments().clear();
    getBannedTurns().clear();
  }

  /**
   * Check if the layer has any connectoid links
   *
   * @return true when present, false otherwise
   */
  public default boolean hasConnectoidLinks(){
    return getConnectoidLinks()!=null && !getConnectoidLinks().isEmpty();
  }

  /**
   * Check if the layer has any connectoid segments
   *
   * @return true when present, false otherwise
   */
  public default boolean hasConnectoidSegments(){
    return getConnectoidSegments()!=null && !getConnectoidSegments().isEmpty();
  }

  /**
   * Check if the layer has any banned turns
   *
   * @return true when present, false otherwise
   */
  public default boolean hasBannedTurns(){
    return getBannedTurns()!=null && !getBannedTurns().isEmpty();
  }

}
