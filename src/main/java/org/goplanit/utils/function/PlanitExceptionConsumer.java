package org.goplanit.utils.function;

import org.goplanit.utils.exceptions.PlanItException;

/**
 * Allows for a consumer interface that throws PlanitExceptions
 * 
 * @author markr
 *
 * @param <T> type to consume
 */
@FunctionalInterface
public interface PlanitExceptionConsumer<T> {
   /**
    * Consume the given argument
    *
    * @param t to consume
    * @throws PlanItException thrown when error
    */
   void accept(T t) throws PlanItException;
}
 