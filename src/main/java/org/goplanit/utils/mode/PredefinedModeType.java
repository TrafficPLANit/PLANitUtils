package org.goplanit.utils.mode;

import java.util.EnumSet;

/**
 * PLANit allows users to come up with their own modes, but suggests a number of predefined modes to use. These help
 * to get started quickly, or to convert networks of one type to another with the PLANit memory model as intermediary,
 * which needs some kind of mapping between known modes.
 * <p>
 * When a custom mode is used, i.e., the mode factory is not used to create one of the defaults, the type of the mode
 * is automatically set to CUSTOM
 * </p>
 * 
 * @author markr
 *
 */
public enum PredefinedModeType {

  /** bicycle */
  BICYCLE("bicycle"),
  /** custom mode, i.e., not one of the predefined modes */
  CUSTOM("custom"), 
  /** car */
  CAR("car"),
  /** car share */
  CAR_SHARE("car_share"),
  /** high occupancy car */
  CAR_HIGH_OCCUPANCY("car_hov"),
  /** bus */
  BUS("bus"),
  /** pedestrian */
  PEDESTRIAN("pedestrian"),
  /** motor bike */
  MOTOR_BIKE("motor_bike"),
  /** subway */
  SUBWAY("subway"),
  /** train */
  TRAIN("train"), 
  /** tram */
  TRAM("tram"),
  /** light rail */
  LIGHTRAIL("light_rail"),
  /** ferry */
  FERRY("ferry"),
  /** non-articulated goods vehicle, up to 3.5 tonnes */
  GOODS_VEHICLE("goods"),
  /** non-articulated goods vehicle, over 3.5 tonnes */
  HEAVY_GOODS_VEHICLE("hgv"),
  /** articulated large truck */
  LARGE_HEAVY_GOODS_VEHICLE("lhgv"),
  /** non-shared payment taxi (likes) */
  TAXI("taxi"),
  /** shared payment ride likes (uber, didi, etc.) */
  RIDE_SHARE("ride_share");

  
  /** string representation of predefined mode type */
  private final String value;
  
  /** constructor
   * @param v string representation of predefined mode
   */
  PredefinedModeType(final String v) {
    value = v;
  }

  /**
   * Collect string value
   * @return value
   */
  public final String value() {
    return value;
  }
  
  /** convert string to enum. When no match can be found, the custom type is returned
   * @param predefinedModeTypeValue to convert to enum
   * @return the enum value, CUSTOM when no match could be found
   */
  public static PredefinedModeType create(final String predefinedModeTypeValue) {
    if(BICYCLE.value().equals(predefinedModeTypeValue)) {
      return BICYCLE;
    }else if(CAR.value().equals(predefinedModeTypeValue)) {
      return CAR;
    }else if(CAR_SHARE.value().equals(predefinedModeTypeValue)) {
      return CAR_SHARE;
    }else if(CAR_HIGH_OCCUPANCY.value().equals(predefinedModeTypeValue)) {
      return CAR_HIGH_OCCUPANCY;
    }else if(BUS.value().equals(predefinedModeTypeValue)) {
      return BUS;
    }else if(PEDESTRIAN.value().equals(predefinedModeTypeValue)) {
      return PEDESTRIAN;
    }else if(MOTOR_BIKE.value().equals(predefinedModeTypeValue)) {
      return MOTOR_BIKE;
    }else if(SUBWAY.value().equals(predefinedModeTypeValue)) {
      return SUBWAY;      
    }else if(TRAIN.value().equals(predefinedModeTypeValue)) {
      return TRAIN;
    }else if(TRAM.value().equals(predefinedModeTypeValue)) {
      return TRAM;
    }else if(LIGHTRAIL.value().equals(predefinedModeTypeValue)) {
      return LIGHTRAIL;
    }else if(GOODS_VEHICLE.value().equals(predefinedModeTypeValue)) {
      return GOODS_VEHICLE;
    }else if(HEAVY_GOODS_VEHICLE.value().equals(predefinedModeTypeValue)) {
      return HEAVY_GOODS_VEHICLE;
    }else if(LARGE_HEAVY_GOODS_VEHICLE.value().equals(predefinedModeTypeValue)) {
      return LARGE_HEAVY_GOODS_VEHICLE;
    }else if(FERRY.value().equals(predefinedModeTypeValue)) {
      return FERRY;
    }else if(TAXI.value().equals(predefinedModeTypeValue)) {
      return TAXI;
    }else if(RIDE_SHARE.value().equals(predefinedModeTypeValue)) {
      return RIDE_SHARE;
    }
    else {
      return CUSTOM;
    }
  }
  
  /** Collect all predefined mode types
   * 
   * @param excludedModeTypes option to exclude predefined custom modes from the result
   * @return predefined mode types minus excluded types
   */
  public static EnumSet<PredefinedModeType> getPredefinedModeTypesWithout(PredefinedModeType... excludedModeTypes) {
    EnumSet<PredefinedModeType> allPredefinedModeTypes = getPredefinedModeTypes();
    for (PredefinedModeType excludedModeType : excludedModeTypes) {
      allPredefinedModeTypes.remove(excludedModeType);
    }
    return allPredefinedModeTypes;
  }
  
  /** collect all predefined mode types
   * 
   * @return predefined mode types
   */
  public static EnumSet<PredefinedModeType> getPredefinedModeTypes() {
    return EnumSet.allOf(PredefinedModeType.class);
  }

  /**
   * pedestrian and bicycle are considered active modes
   *
   * @return true when active
   */
  public boolean isActiveModeType() {
    return this.equals( PredefinedModeType.BICYCLE) || this.equals( PredefinedModeType.PEDESTRIAN);
  }

  /**
   * Who drives this mode type: one of the people travelling in it for the cars, the motorbike, the bicycle and the
   * goods vehicles, someone else for a taxi, ride share or public transport, and nobody when walking. A predefined
   * mode's usability features take it from here
   *
   * @return driver type, null for the custom type, as a custom mode says it in its own features
   */
  public DriverType getDriverType() {
    switch (this) {
      case CAR:
      case CAR_SHARE:
      case CAR_HIGH_OCCUPANCY:
      case MOTOR_BIKE:
      case BICYCLE:
      case GOODS_VEHICLE:
      case HEAVY_GOODS_VEHICLE:
      case LARGE_HEAVY_GOODS_VEHICLE:
        return DriverType.TRAVELLER;
      case TAXI:
      case RIDE_SHARE:
      case BUS:
      case TRAM:
      case LIGHTRAIL:
      case SUBWAY:
      case TRAIN:
      case FERRY:
        return DriverType.OPERATOR;
      case PEDESTRIAN:
        return DriverType.NONE;
      default:
        return null;
    }
  }
}
