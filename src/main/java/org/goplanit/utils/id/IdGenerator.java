package org.goplanit.utils.id;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Convenience class to track unique ids across the classes that use a generator for their id members. Ids are
 * generated from zero, consecutively. They are unique per parent: when the same class is registered twice with
 * different parents, its ids are unique per parent but not across parents.
 * <p>
 * Ids may be taken from several threads at once, of one token or of different ones: every method touching the tokens
 * holds the class's lock. Without it, two threads registering a new token at the same moment could corrupt the one map
 * of tokens, and two threads taking ids of one token could get the same id.
 * </p>
 *
 * @author markr
 *
 */
public final class IdGenerator {
  
  /** the logger */
  private static final Logger LOGGER = Logger.getLogger(IdGenerator.class.getCanonicalName());
  
  /** track unique id's per group and specific class */
  private static Map<IdGroupingToken, LocalIdGenerator> idGroups = new HashMap<IdGroupingToken,LocalIdGenerator>();
   
  /** Default constructor. */
  public IdGenerator() {
  }

  /**
   * Create new idGenerators for this group such that we track unique id's within
   * this group
   * 
   * @param token the group for which ids will be generated
   * @return created IdGenerator
   */
  private static synchronized LocalIdGenerator createIdGeneratorForParent(IdGroupingToken token) {
    LocalIdGenerator idGenerator = new LocalIdGenerator();
    idGroups.put(token, idGenerator);
    LOGGER.fine("created id group for" + token.toString());
    return idGroups.get(token);
  }  
  
  /**
   * Generate a unique id for the chosen class
   * 
   * @param token the group for which the id is created
   * @param theClass the class for which the id is being generated
   * @return the generated id
   */
  public static synchronized long generateId(IdGroupingToken token, Class<?> theClass) {
    LocalIdGenerator idGeneratorForGroup = null;
    if (!idGroups.containsKey(token)) {
      idGeneratorForGroup = createIdGeneratorForParent(token);
    } else {
      idGeneratorForGroup = idGroups.get(token);
    }
    return idGeneratorForGroup.generateId(theClass);
  }
  
  /**
   * Reset the id generation across all registered tokens
   */
  public static synchronized void reset() {
    idGroups.clear();
  }

  /**
   * Reset the id generation for a specific token
   * 
   * @param groupId to reset
   */
  public static synchronized void reset(IdGroupingToken groupId) {
    if(idGroups.containsKey(groupId)) {
      idGroups.get(groupId).reset();
    }
  }  
  
  /**
   * Reset the id generation for a specific token and class
   * 
   * @param groupId to reset
   * @param theClass to reset
   */
  public static synchronized void reset(IdGroupingToken groupId, Class<?> theClass ) {
    if( idGroups.containsKey(groupId)) {
        idGroups.get(groupId).reset(theClass);
    }
  } 
  
  /**
   * Reset the id generation for a specific token and class to the given offset
   * 
   * @param groupId to reset
   * @param theClass to reset
   * @param offset to use
   */  
  public static synchronized void resetTo(IdGroupingToken groupId, Class<?> theClass, long offset) {
    if( idGroups.containsKey(groupId)) {
      idGroups.get(groupId).resetTo(theClass, offset);
  }
  }  
  
  /** Factory method to create a new id grouping token
   * @param groupDescription description for the group
   * @return idGroupingToken that has been created
   */
  public static IdGroupingToken createIdGroupingToken(String groupDescription) {
    return IdGroupingToken.create(groupDescription);
  }
  
  /** Factory method to create a new id grouping token based on the class instance simple name and the instance id
   * This allows for a human readable token as well as a unique token
   * 
   * @param groupOwner group owner
   * @param groupOwnerId id of the group owner
   * @return idGroupingToken that has been created
   */
  public static IdGroupingToken createIdGroupingToken(Object groupOwner, long groupOwnerId) {
    return new IdGroupingToken(groupOwner.getClass().getSimpleName()+"-"+ groupOwnerId);
  }  
  
  /** collect the latest generated id for a given class and token
   * @param token to use
   * @param theClass to use
   * @return latest generated id, -1 if not available
   */
  public static synchronized long getLatestIdForToken(IdGroupingToken token, Class<?> theClass) {
    if (idGroups.containsKey(token)) {
      LocalIdGenerator idGeneratorForGroup = idGroups.get(token);
      if(idGeneratorForGroup != null) {
        return idGeneratorForGroup.getLatestGeneratedId(theClass);
      }
    }
    return -1;
  }

  /** Check if token exists
   * @param token to use
   * @return true if present, false otherwise
   */
  public static synchronized boolean hasToken(IdGroupingToken token) {
    return idGroups.containsKey(token);
  }




}
