package org.goplanit.utils.graph.directed.acyclic;

import java.util.Deque;
import java.util.Iterator;
import java.util.Set;

import org.goplanit.utils.graph.Edge;
import org.goplanit.utils.graph.directed.DirectedEdge;
import org.goplanit.utils.graph.directed.UntypedDirectedSubGraph;
import org.goplanit.utils.graph.directed.DirectedVertex;
import org.goplanit.utils.graph.directed.EdgeSegment;

/**
 * An untyped acyclic sub graph contains a subset of a full graph without cycles, with generics for its vertices and
 * edges. The active subset is tracked by registering its edge segments, which are directed by definition.
 * <p>
 * A topological sort on the current state of the graph allows fast traversal of the graph for various algorithms
 * (shortest path). It also reveals if the graph is still acyclic.
 * </p>
 * <p>
 * For flexibility, nothing is required about how its edges, vertices and edge segments are configured: they may
 * combine other graphs. As long as their internal structure (downstream and upstream vertices, exit and entry
 * segments) forms a valid acyclic graph, any implementation should be able to deal with it.
 * </p>
 *
 * @author markr
 *
 * @param <V> type of vertex
 * @param <E> type of edge
 * @param <ES> type of edge segment
 */
public interface UntypedACyclicSubGraph<V extends DirectedVertex, E extends DirectedEdge, ES extends EdgeSegment>
        extends UntypedDirectedSubGraph<V, E, ES>, Iterable<V> {

  /**
   * Root vertices of this acyclic graph. Roots can either be a starting point or end point depending on the
   * direction of the dag
   * 
   * @return root vertices
   */
  public abstract Set<V> getRootVertices();
  
  /**
   * Add a new root vertex
   * 
   * @param rootVertex to add
   */
  public abstract void addRootVertex(V rootVertex);  

  /**
   * Indicates if the direction of the graph is inverted, i.e., when inverted the root vertex is the final
   * vertex and all other vertices precede it, otherwise it is a starting
   * point and all other vertices succeed it
   * 
   * @return true when inverted, false otherwise
   */
  public abstract boolean isDirectionInverted();

  /**
   * Perform a topological sort on this graph. It is expected that this is conducted before any operations that require
   * this sorting to be in place are invoked, e.g., min-max path tree for example.
   * 
   * @param update when true the topological sort is conducted based on the current state of the subgraph, when false
   *               the most recent (if any) result is returned
   * @return return topological sorting found, null when it was found not to be possible to create a topological sorting
   */
  public abstract Deque<V> topologicalSort(boolean update);

  /**
   * Collect iterator over topologically sorted vertices
   * 
   * @param update when true the topological sort is conducted based on the current state of the subgraph,
   *               when false the most recent (if any) result is returned
   * @return iterator
   */
  public default Iterator<V> getTopologicalIterator(boolean update) {
    return getTopologicalIterator(update, false);
  }

  /**
   * Collect iterator over topologically sorted vertices
   * 
   * @param update             when true the topological sort is conducted based on the current state of the subgraph,
   *                           when false the most recent (if any) result is returned
   * @param reverseIterator when true, iterator direction is reversed, when false it is not
   * @return iterator
   */
  public default Iterator<V> getTopologicalIterator(boolean update, boolean reverseIterator) {
    var topologicallySortedVertices = topologicalSort(update);
    if(topologicallySortedVertices == null){
      return null;
    }
    return reverseIterator ? topologicallySortedVertices.descendingIterator() : topologicallySortedVertices.iterator();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract UntypedACyclicSubGraph<V, E, ES> shallowClone();

  /**
   * {@inheritDoc}
   */
  @Override
  public abstract UntypedACyclicSubGraph<V, E, ES> deepClone();

}
