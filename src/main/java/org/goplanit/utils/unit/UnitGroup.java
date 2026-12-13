package org.goplanit.utils.unit;

/** Groups of unit types, unit types within one group are compatible */
public enum UnitGroup {

  /** no unit */
  NONE,
  /** vehicle units */
  VEHICLES,  
  /** distance units */
  DISTANCE,       
  /** time units */
  TIME,
  /** SRS based units */
  SRS;
}
