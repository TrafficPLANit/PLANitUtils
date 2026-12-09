package org.goplanit.utils.unit;

import java.util.logging.Logger;

import org.goplanit.utils.exceptions.PlanItException;
import org.goplanit.utils.exceptions.PlanItRunTimeException;

/** Unit class for all distance related units
 * 
 * @author markr
 *
 */
public class DistanceUnit extends SimpleUnit{
  
  /**
   * Logger to use
   */
  private static final Logger LOGGER = Logger.getLogger(DistanceUnit.class.getCanonicalName());

  /**
   * km to meter conversion multiplier
   */
  private static final double KM_2_METER = 1000;

  /** mile to meter conversion multiplier, the international mile */
  private static final double MILE_2_METER = 1609.344;

  /** foot to meter conversion multiplier, the international foot */
  private static final double FOOT_2_METER = 0.3048;

  /** nautical mile to meter conversion multiplier, the international nautical mile */
  private static final double NAUTICAL_MILE_2_METER = 1852;

  /**
   * The meters in one of the given distance unit type
   *
   * @param unitType distance unit type
   * @return meters per unit
   */
  private static double getMetersPerUnit(UnitType unitType) {
    if(unitType==null) {
      throw new PlanItRunTimeException("Distance unit null, conversion infeasible");
    }
    switch (unitType) {
    case METER:
      return 1;
    case KM:
      return KM_2_METER;
    case MILE:
      return MILE_2_METER;
    case FOOT:
      return FOOT_2_METER;
    case NAUTICAL_MILE:
      return NAUTICAL_MILE_2_METER;
    default:
      throw new PlanItRunTimeException("Conversion illegal or not supported for distance unit %s", unitType);
    }
  }

  /**
   * Convert a distance from one distance unit type to another, through the meters per unit of each, so any two
   * convert
   *
   * @param from unit type of the value
   * @param to unit type to convert to
   * @param value to convert
   * @return converted value
   */
  private static double convert(UnitType from, UnitType to, double value) {
    if(from == to) {
      return value;
    }
    return value * getMetersPerUnit(from) / getMetersPerUnit(to);
  }

  /** Constructor
   *
   * @param unitType to use
   */
  protected DistanceUnit(UnitType unitType) {
    super(unitType);
    if(!unitType.group.equals(UnitGroup.DISTANCE)) {
      LOGGER.warning(String.format("Invalid unit type %s for distance based unit",unitType.name));
      unitType = UnitType.NONE;
    }
  }

  /** convert meter to...
   * @param to to unit
   * @param value to convert
   * @return converted value
   */
  public static double convertMeterTo(UnitType to, double value) {
    return convert(UnitType.METER, to, value);
  }

  /** convert km to...
   * @param to to unit
   * @param value to convert
   * @return converted value
   */
  public static double convertKmTo(UnitType to, double value){
    return convert(UnitType.KM, to, value);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public double convertTo(Unit to, double value){
    return convert(unitType, ((DistanceUnit) to).unitType, value);
  }

}
