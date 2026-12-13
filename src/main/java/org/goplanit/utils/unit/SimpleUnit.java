package org.goplanit.utils.unit;

import org.goplanit.utils.exceptions.ExceptionUtils;

import java.util.Locale;

/** Simple unit that comprises a single unit
 * 
 * @author markr
 *
 */
public abstract class SimpleUnit implements Unit {
  
  /**
   * type of the unit 
   */
  protected UnitType unitType;

  /** Constructor
   * @param unitType to use
   */
  protected SimpleUnit (UnitType unitType) {
    super();
    this.unitType = unitType;
  }

  /**
   * The unit of the unit type with the given name, as a settings file gives it, refused when that type is in another
   * group: {@code fromUnitTypeName("MILE", UnitGroup.DISTANCE)} gives miles, while
   * {@code fromUnitTypeName("HOUR", UnitGroup.DISTANCE)} and {@code fromUnitTypeName("MILES", UnitGroup.DISTANCE)} are
   * refused
   *
   * @param name of the unit type, such as MILE
   * @param group the unit type must be in, such as {@link UnitGroup#DISTANCE}
   * @return the unit
   * @throws IllegalArgumentException when no unit type has the name, or it is in another group
   */
  public static SimpleUnit fromUnitTypeName(String name, UnitGroup group) {
    /* throws an IllegalArgumentException for a name of no unit type */
    var unitType = UnitType.valueOf(name);
    ExceptionUtils.throwIllegalArgumentIf(unitType.getGroup() != group, "%s is no %s unit", name,
        group.name().toLowerCase(Locale.ROOT));
    return Unit.of(unitType);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public boolean isCombinedUnit() {
    return false;
  }

  /**
   * The type of this unit, such as {@link UnitType#HOUR}
   *
   * @return the type
   */
  public UnitType getUnitType() {
    return unitType;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public boolean canConvertTo(Unit other){
    if(other.isCombinedUnit()) {
      return false;
    }
    return unitType.isCompatible(((SimpleUnit)other).unitType);
  }
  
  /**
   * {@inheritDoc}
   */  
  @Override
  public String toString() {
    return unitType.getName();
  }

  /**
   * {@inheritDoc}
   */  
  @Override
  public boolean equals(Object o) {
    if (this == o) {
        return true;
    }
    if (o == null) {
        return false;
    }
    if (getClass() != o.getClass()) {
      return false;
    }      
    SimpleUnit unit = (SimpleUnit) o;
    return unit.unitType.equals(this.unitType);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public int hashCode() {
    return unitType.hashCode();
  }
}

