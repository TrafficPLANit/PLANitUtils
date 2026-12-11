package org.goplanit.utils.unit;

public enum UnitType {

  NONE(UnitGroup.NONE,""),
  VEH(UnitGroup.VEHICLES,"VEH"),
  PCU(UnitGroup.VEHICLES,"PCU"),
  KM(UnitGroup.DISTANCE,"KM"),
  METER(UnitGroup.DISTANCE,"M"),
  MILE(UnitGroup.DISTANCE,"MI"),
  FOOT(UnitGroup.DISTANCE,"FT"),
  NAUTICAL_MILE(UnitGroup.DISTANCE,"NMI"),
  HOUR(UnitGroup.TIME,"H"),
  MINUTE(UnitGroup.TIME,"MIN"),
  SECOND(UnitGroup.TIME,"S"),
  MILLISECOND(UnitGroup.TIME,"MS"),
  SRS(UnitGroup.SRS,"SRS");
  
  protected UnitGroup group;
  
  protected String name;
  
  UnitType(final UnitGroup group, final String name) {
    this.group = group;
    this.name = name;
  }
  
  public String getName() {
    return name;
  }
  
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
