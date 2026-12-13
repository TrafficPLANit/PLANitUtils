package org.goplanit.utils.mode;

/**
 * Indicates how a mode is used; part of usability features
 * 
 * @author markr
 *
 */
public enum UseOfModeType {
  
  /** private use */
  PRIVATE,
  /** goods */
  GOODS,
  /** public transport */
  PUBLIC,
  /** ride share */
  RIDE_SHARE,
  /** taxi */
  TAXI,
  /** emergency */
  EMERGENCY,
  /** active, e.g., walking or cycling */
  ACTIVE
}
