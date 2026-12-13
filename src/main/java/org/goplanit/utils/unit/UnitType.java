package org.goplanit.utils.unit;

/** Unit types, each belonging to a {@link UnitGroup} */
public enum UnitType {

  /** no unit */
  NONE(UnitGroup.NONE,""),
  /** vehicles */
  VEH(UnitGroup.VEHICLES,"VEH"),
  /** passenger car units */
  PCU(UnitGroup.VEHICLES,"PCU"),
  /** kilometre */
  KM(UnitGroup.DISTANCE,"KM"),
  /** metre */
  METER(UnitGroup.DISTANCE,"M"),
  /** mile */
  MILE(UnitGroup.DISTANCE,"MI"),
  /** foot */
  FOOT(UnitGroup.DISTANCE,"FT"),
  /** nautical mile */
  NAUTICAL_MILE(UnitGroup.DISTANCE,"NMI"),
  /** hour */
  HOUR(UnitGroup.TIME,"H"),
  /** minute */
  MINUTE(UnitGroup.TIME,"MIN"),
  /** second */
  SECOND(UnitGroup.TIME,"S"),
  /** millisecond */
  MILLISECOND(UnitGroup.TIME,"MS"),
  /** SRS based unit */
  SRS(UnitGroup.SRS,"SRS");
  
  /** group the unit type belongs to */
  protected UnitGroup group;
  
  /** name of the unit type */
  protected String name;
  
  UnitType(final UnitGroup group, final String name) {
    this.group = group;
    this.name = name;
  }
  
  /**
   * Name of the unit type
   *
   * @return name
   */
  public String getName() {
    return name;
  }
  
  /**
   * Group the unit type belongs to
   *
   * @return group
   */
  public UnitGroup getGroup() {
    return group;
  }

  /** Verify compatibility based on whther or not the types belong to the same group
   * 
   * @param unitType to verify
   * @return true when in the same group, false otherwise
   */
  public boolean isCompatible(UnitType unitType) {
    return group.equals(unitType.group);
  }
}
