package org.goplanit.utils.graph.directed;

import org.goplanit.utils.graph.UntypedDirectedGraph;

/**
 * Interface for a directed graph with explicit container types rather than the base containers. This is
 * useful when the graph is exposed and the typed containers are needed to gain access to more specific
 * functionality without having to cast.
 * 
 * @author markr
 * @param <V> type of vertex
 * @param <E> type of edge
 * @param <ES> type of edge segment
 */
public interface DirectedGraph<V extends DirectedVertex, E extends DirectedEdge, ES extends EdgeSegment>
        extends UntypedDirectedGraph<V,E,ES> {

    
}
