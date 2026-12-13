package org.goplanit.utils.zoning;

/**
 * Types of transfer zones to more easily identify their purpose
 * 
 * @author markr
 *
 */
public enum TransferZoneType {

  /** none */
  NONE("none"),
  /** platform */
  PLATFORM("platform"),
  /** pole */
  POLE("pole"),
  /** small station */
  SMALL_STATION("small station"),
  /** station */
  STATION("station"),
  /** unknown */
  UNKNOWN("unknown");
  
  
  private final String value;
  
  /** Colect the value
   * @return value
   */
  public String value() {
    return value;
  }
  
  /** Constructor
   * @param value representation of enum
   */
  TransferZoneType(String value){
    this.value = value;
  }
}
