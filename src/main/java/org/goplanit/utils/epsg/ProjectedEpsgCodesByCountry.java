package org.goplanit.utils.epsg;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Logger;

import org.goplanit.utils.locale.CountryNames;

/**
 * convenience method that provides a mapping from country name to a possible EPSG coordinate 
 * reference system code, e.g., "EPSG:1234". This list is currently hard coded and limited but
 * we hope to extend it and make it more flexible over time
 * 
 * @author markr
 *
 */
public class ProjectedEpsgCodesByCountry {
  
  /** logger to use */
  @SuppressWarnings("unused")
  private static final Logger LOGGER = Logger.getLogger(ProjectedEpsgCodesByCountry.class.getCanonicalName());
  
  /** Area of use: Australia, EPSG:3112 */
  public static final String AUSTRALIA_LAMBERT = "EPSG:3112";
  
  /** Area of use: Germany, 3-degree Gauss-Kruger zone 4, EPSG:31468 */
  public static final String GERMANY_DHDN = "EPSG:31468";
  
  /** Area of use: Netherlands, Rijks Driehoek Stelsel, EPSG:28992 */
  public static final String NETHERLANDS_RDS = "EPSG:28992";
  
  /** Area of use: world, EPSG:4326, accessible via countryname: "global" as CountryNames.GLOBAL */
  public static final String WORLD_WG84 = "EPSG:4326";

  /** web mercator, projected version of WGS84 */
  public static final String WORLD_PROJECTED_WGS84 = "EPSG:3857";
  
  /** mapping of country names to expected most commonly used EPSG code */
  protected static final HashMap<String, String> countryToEpsgCodes = new HashMap<String, String>();
  
  /** Default constructor. */
  public ProjectedEpsgCodesByCountry() {
  }

  /** add a mapping to the register
   * 
   * @param countryName to use
   * @param epsgCode to use
   */
  protected static void add(String countryName, String epsgCode) {
    countryToEpsgCodes.put(countryName, epsgCode);
  }
    
  /* populate */
  static {
    /* generic */
    add(CountryNames.WORLD, WORLD_WG84);
    /* actual countries */
    add(CountryNames.GERMANY, GERMANY_DHDN);
    add(CountryNames.NETHERLANDS, NETHERLANDS_RDS);
    add(CountryNames.AUSTRALIA,AUSTRALIA_LAMBERT);
  }
  
  /** collect the epsg most likely applicable code based on the country name. 
   * If no mapping exists yet null is returned
   * 
   * @param countryName to use
   * @return epsg code string
   */
  public static String getEpsg(String countryName) {
    return countryToEpsgCodes.get(countryName);
  }

  /**
   * Check if an EPSG code is defined for the country name
   *
   * @param countryName to use
   * @return true when defined, false otherwise
   */
  public static boolean hasEpsgDefined(String countryName) {
    return countryToEpsgCodes.containsKey(countryName);
  }

  /**
   * Get all country names for which a projected EPSG mapping is defined.
   *
   * @return sorted country names
   */
  public static List<String> getCountryNames() {
    var countryNames = new ArrayList<>(countryToEpsgCodes.keySet());
    Collections.sort(countryNames);
    return countryNames;
  }

}
