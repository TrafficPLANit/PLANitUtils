package org.goplanit.utils.id;

import org.goplanit.utils.arrays.ArrayUtils;
import org.goplanit.utils.network.layer.macroscopic.MacroscopicLinkSegmentType;
import org.goplanit.utils.network.layer.macroscopic.MacroscopicLinkSegmentTypes;
import org.goplanit.utils.service.routed.RoutedTripSchedule;
import org.goplanit.utils.wrapper.LongMapWrapper;

import java.lang.reflect.Array;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Container class for any managed id derived entities and a factory to create them
 * 
 * @author markr
 *
 * @param <E> type of managed id entity
 */
public interface ManagedIdEntities<E extends ManagedId> extends LongMapWrapper<E> {

  /** Factory to create instance of managed id entity (for this container class)
   * 
   * @return entity factory
   */
  public abstract ManagedIdEntityFactory<E> getFactory();
  
  /**
   * Collect the class identifier used for the managed ids within the id group for instances of this class used in this
   * container
   * 
   * @return managedIdClass for instances this factory creates
   */
  public abstract Class<? extends ManagedId> getManagedIdClass();
      
  /**
   * Recreate the ids for all registered entities with or without resetting, this includes child managed ids, i.e.,
   * nested managedIdentities containers if so indicated
   * 
   * @param resetManagedIdClass when true we reset the managedId's counter to zero (via its id class) before
   *                            recreating the ids, otherwise we simply recreate the managed id by
   *                            starting with the next available id without resetting
   */
  public abstract void recreateIds(boolean resetManagedIdClass);
    
  /**
   * Shallow clone implementation
   * 
   * @return clone of entities
   */
  public abstract ManagedIdEntities<E> shallowClone();

  /**
   * Deep clone implementation
   *
   * @return deep copy of entities
   */
  public abstract ManagedIdEntities<E> deepClone();

  /**
   * Deep clone implementation where the mapping for its internal copies is captured by the provided mapper
   *
   * @param mapper to apply to each mapping between original and copy
   * @return copy
   */
  public abstract ManagedIdEntities<E> deepCloneWithMapping(BiConsumer<E, E> mapper);
    
  /** Verify if present
   * 
   * @param id to verify
   * @return true when present false otherwise
   */
  public default boolean containsKey(long id) {
    return get(id) != null;
  }
  
  /**
   * Identical to {@link #recreateIds(boolean)}
   */
  public default void recreateIds() {
    recreateIds(true);
  }

  /**
   * Clear the entries, and reset the managed ids if requested, so the managed ids start from zero again when the
   * container is reused. Entries that are, or contain, managed entities themselves are reset as well
   *
   * @param resetManagedIdToken when true rest token such that new entries will start from zero
   */
  public default void reset(boolean resetManagedIdToken) {
    for(E entry : this) {
      entry.resetChildManagedIdEntities();
    }
    clear();
    if(resetManagedIdToken) {
      IdGenerator.reset(getFactory().getIdGroupingToken(), getManagedIdClass());
    }
  }

  /**
   * Clear the entries and reset the managed ids, so the managed ids start from zero again when the container is
   * reused. Entries that are, or contain, managed entities themselves are reset as well
   */
  public default void reset() {
    reset(true);
  }

  /**
   * Group the entities by the key the classifier gives, each group in the order its first entity comes in the container,
   * and its entities in the order of the container. An entity whose key is null is left out, such as a person without a
   * household when grouping persons by household
   * <p>
   * {@link Collectors#groupingBy(Function)} throws on a null key, so the groups are collected here instead. The groups
   * keep the order of the container rather than that of the keys' hash codes, so a caller going through them in turn
   * does the same whatever ids the keys carry.
   * </p>
   *
   * @param classifier for group by
   * @return map with key containing the classifier and value being a list of matched entities in the container
   * @param <K> classifier to apply
   */
  public default <K> Map<K, List<E>> groupBy(Function<? super E, ? extends K> classifier){
    var groups = new LinkedHashMap<K, List<E>>();
    this.stream().forEach(entity -> {
      K key = classifier.apply(entity);
      if (key != null) {
        groups.computeIfAbsent(key, newKey -> new ArrayList<>()).add(entity);
      }
    });
    return groups;
  }

  /** Stream the container sorted by the given sort function
   *
   * @param sortFunction to apply
   * @return sorted stream
   * @param <T> the type to sort on which must be comparable
   * @param <F> the return type of the stream entries
   */
  @SuppressWarnings("unchecked")
  public default <T extends Comparable<T>, F extends E> Stream<F> streamSortedBy(Function<? super E, T> sortFunction){
    return (Stream<F>) this.stream().sorted(Comparator.comparing(sortFunction));
  }

  /**
   * Lay an index on the entities based on provided mapping function which is used to construct the index.
   * It is assumed the index is unique.
   *
   * @param mappingFunction to construct keys in resulting index map
   * @return map with key being the index and value containing the original entity
   * @param <T> type of the index
   */
  public default <T> Map<T,E> createIndex(Function<E,T> mappingFunction){
    return this.stream().collect(Collectors.toMap(mappingFunction, Function.identity()));
  }

  /**
   * Lay an index on the entities based on provided mapping function which is used to construct the index.
   * It is assumed the index is not unique. An entity whose key is null is left out, see {@link #groupBy(Function)}
   *
   * @param mappingFunction to construct keys in resulting index map
   * @return map with key being the index and value containing original entities relating to it
   * @param <T> type of the index
   */
  public default <T> Map<T,List<E>> createGroupByIndex(Function<E, T> mappingFunction){
    return groupBy(mappingFunction);
  }

  /**
   * Create a raw array where each entity is indexed by its id. Explicitly construct of type E which is likely
   * more specific than the managedIdClass identifier
   *
   * @param theClazz the specific class type
   * @return id indexed raw array
   */
  public default E[] toIdIndexedArray(Class<E> theClazz){
    E[] indexedArray = ArrayUtils.createGenericTypedArray(theClazz,size());
    this.stream().forEach( e -> indexedArray[ (int) e.getId()] = e);
    return indexedArray;
  }

  /**
   * Create a raw array where each entity is indexed by its id. type is based on managedIdClass which is not know
   * at runtime so defaults to a raw array of ManagedIds which may be cast by called if needed
   *
   * @return id indexed raw array
   */
  public default ManagedId[] toIdIndexedArray(){
    ManagedId[] indexedArray = ArrayUtils.createGenericTypedArray(getManagedIdClass(),size());
    this.stream().forEach( e -> indexedArray[ (int) e.getId()] = e);
    return indexedArray;
  }
}
