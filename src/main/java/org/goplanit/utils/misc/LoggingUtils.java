package org.goplanit.utils.misc;

import org.goplanit.utils.time.TimePeriod;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * some utilities for consistent logging message creation in PLANit
 * 
 * @author markr
 */
public class LoggingUtils {

  /** width used for aligned settings labels */
  private static final int SETTINGS_LABEL_WIDTH = 45;

  /** what a value that is not set logs */
  private static final String NOT_SET = "not set";

  /** Default constructor. */
  public LoggingUtils() {
  }

  /** Two spaces of indentation per nesting level, none for level 0 or below
   *
   * @param level of nesting
   * @return the indentation
   */
  private static String createIndentation(int level) {
    return level > 0 ? "  ".repeat(level) : "";
  }

  /** What a setting with no values logs, see {@link #noneIfEmpty(Collection)} */
  public static final String NONE = "none";

  /** Surround string with brackets "[%s]"
   * 
   * @param message to surround with brackets
   * @return bracketed string
   */
  public static String surroundWithBrackets(String message) {
    return String.format("[%s] ", message);
  }

  /**
   * Express a count as an absolute number with its share of a total, e.g. "27 (0.1% of total)", so a log entry
   * conveys the scale of an issue as well as its size
   *
   * @param count to express
   * @param total to express the count as a share of, when zero or negative only the count is returned
   * @return combined string
   */
  public static String countWithPercentage(long count, long total) {
    return countWithPercentage(count, total, "total");
  }

  /**
   * Create a count followed by its share of the given total, naming what that total is so a share is read against the
   * population it was actually measured against
   *
   * @param count to report
   * @param total the count is a share of
   * @param totalLabel naming what the total holds
   * @return created string, the count on its own when there is no total to divide by
   */
  public static String countWithPercentage(long count, long total, String totalLabel) {
    if (total <= 0) {
      return String.valueOf(count);
    }
    return String.format("%d (%.2f%% of %s)", count, (100.0 * count) / total, totalLabel);
  }

  /**
   * A message listing problems: a heading giving their number, then each problem on a line of its own. For example,
   * "YAML has" and two problems give "YAML has 2 problem(s):" with the two problems on the lines after it, so an
   * exception holding several problems shows them all at once
   *
   * @param subject what has the problems, with its verb, such as "YAML has"
   * @param problems to list, each written by its toString, in order
   * @return the message
   */
  public static String problemsMessage(String subject, Collection<?> problems) {
    return String.format("%s %d problem(s):%n", subject, problems.size()) +
        problems.stream().map(String::valueOf).collect(Collectors.joining(System.lineSeparator()));
  }
  
  /**
   * Create a prefix for the logger so that all logging items specific to a particular traffic assignment run
   * are prefixed with the exact same string, i.e.  {@code [run id: <id> ]}
   * 
   * @param runId the run id
   * @return runId prefix
   */
  public static String runIdPrefix(long runId) {
    return surroundWithBrackets(String.format("run id: %d", runId));
  }
  
  /**
   * Create a prefix for the logger so that all logging items specific to a particular project
   * are prefixed with the exact same string, i.e.  {@code [project id: <id> ]}
   * 
   * @param projectId the project id
   * @return project prefix
   */  
  public static String projectPrefix(long projectId) {
    return surroundWithBrackets(String.format("project id: %d", projectId));
  }
  
  /**
   * Create a prefix for the logger so that all logging items specific to a particular network
   * are prefixed with the exact same string, i.e.  {@code [network id: <id> ]}
   * 
   * @param networkId the network id
   * @return network prefix
   */    
  public static String networkPrefix(long networkId) {
    return surroundWithBrackets(String.format("network id: %d", networkId));
  }

  /**
   * Create a prefix for the logger so that all logging items specific to a particular network layer
   * are prefixed with the exact same string, i.e.  {@code [n-layer id: <id> ]}
   *
   * @param layerId the network layerid
   * @return network layer prefix
   */
  public static String networkLayerPrefix(long layerId) {
    return surroundWithBrackets(String.format("n-layer id: %d", layerId));
  }

  /**
   * Create a prefix for the logger so that all logging items specific to a particular virtual network layer
   * are prefixed with the exact same string, i.e.  {@code [vn-layer id: <id> ]}
   *
   * @param layerId the network layerid
   * @return network layer prefix
   */
  public static String virtualNetworkLayerPrefix(long layerId) {
    return surroundWithBrackets(String.format("vn-layer id: %d", layerId));
  }
  
  /**
   * Create a prefix for the logger so that all logging items specific to a particular zoning
   * are prefixed with the exact same string, i.e.  {@code [zoning id: <id> ]}
   * 
   * @param zoningId the zoning id
   * @return zoning prefix
   */   
  public static String zoningPrefix(long zoningId) {
    return surroundWithBrackets(String.format("zoning id: %d", zoningId));
  }

  /**
   * Create a prefix for the logger so that all logging items specific to a particular network pricing
   * are prefixed with the exact same string, i.e.  {@code [network pricing id: <id> ]}
   *
   * @param networkPricingId the network pricing id
   * @return network pricing prefix
   */
  public static String networkPricingPrefix(long networkPricingId) {
    return surroundWithBrackets(String.format("network pricing id: %d", networkPricingId));
  }
  
  /**
   * Create a prefix for the logger so that all logging items specific to a particular demands
   * are prefixed with the exact same string, i.e.  {@code [demands id: <id> ]}
   * 
   * @param demandsId the demands id
   * @return demands prefix
   */   
  public static String demandsPrefix(long demandsId) {
    return surroundWithBrackets(String.format("demands id: %d", demandsId));
  }

  /**
   * Create a prefix for the logger so that all logging items specific to a particular discrete demands
   * are prefixed with the exact same string, i.e.  {@code [disc.demands id: <id> ]}
   *
   * @param discreteDemandsId the demands id
   * @return demands prefix
   */
  public static String discreteDemandsPrefix(long discreteDemandsId) {
    return surroundWithBrackets(String.format("disc.demands id: %d", discreteDemandsId));
  }

  /**
   * Create a prefix for the logger so that all logging items specific to a particular service network
   * are prefixed with the exact same string, i.e.  {@code [services network id: <id> ]}
   * 
   * @param serviceNetworkId the id
   * @return service network prefix
   */    
  public static String serviceNetworkPrefix(long serviceNetworkId) {
    return surroundWithBrackets(String.format("services network id: %d", serviceNetworkId));
  }

  /**
   * Create a prefix for the logger so that all logging items specific to a particular service network layer
   * are prefixed with the exact same string, i.e.  {@code [s_layer id: <id> ]}
   *
   * @param serviceNetworkLayerId the id
   * @return service network prefix
   */
  public static String serviceNetworkLayerPrefix(long serviceNetworkLayerId) {
    return surroundWithBrackets(String.format("s_layer id: %d", serviceNetworkLayerId));
  }

  /**
   * Create a prefix for the logger so that all logging items specific to a particular routed services
   * are prefixed with the exact same string, i.e.  {@code [routed services id: <id> ]}
   * 
   * @param routedServicesId the routed services id
   * @return routed services prefix
   */    
  public static String routedServicesPrefix(long routedServicesId) {
    return surroundWithBrackets(String.format("routed services id: %d", routedServicesId));
  }

  /**
   * Create a prefix for the logger so that all logging items specific to a particular routed services layer
   * are prefixed with the exact same string, i.e.  {@code [rs_layer id: <id> ]}
   *
   * @param routedServiceLayerId the routed services id
   * @return routed services prefix
   */
  public static String routedServiceLayerPrefix(long routedServiceLayerId) {
    return surroundWithBrackets(String.format("rs_layer id: %d", routedServiceLayerId));
  }

  
  /**
   * Create a prefix for the logger so that all logging items specific to a particular od path sets
   * are prefixed with the exact same string, i.e.  {@code [od path sets id: <id> ]}
   * 
   * @param odPathSetsId the odPathSets id
   * @return od path sets Prefix
   */     
  public static String odPathSetsPrefix(long odPathSetsId) {
    return surroundWithBrackets(String.format("od path sets id: %d", odPathSetsId));
  }  
  
  /**
   * Create a prefix for the logger so that all logging items specific to a particular output formatters
   * are prefixed with the exact same string, i.e.  {@code [output formatter id: <id> ]}
   * 
   * @param outputFormatterId the output formatter id
   * @return output formatter prefix
   */     
  public static String outputFormatterPrefix(long outputFormatterId) {
    return surroundWithBrackets(String.format("output formatter id: %d", outputFormatterId));
  }  
  
  /**
   * 
   * Create a prefix for the logger so that all logging items specific to a particular time period
   * are prefixed with the exact same string, i.e.  {@code [time period : <external id> (id <id>) ]}
   * 
   * @param timePeriod the time period to create it for
   * @return time period prefix
   */
  public static String timePeriodPrefix(TimePeriod timePeriod) {
    String timePeriodReference = timePeriod.hasExternalId() ?
            "external id: " + timePeriod.getExternalId() :
            (timePeriod.hasXmlId() ? "xml id: "+timePeriod.getXmlId() : "");
    return surroundWithBrackets(String.format("time period: %s (id %d)", timePeriodReference, timePeriod.getId()));
  }  
  
  /**
   * Create a prefix for the logger so that all logging items specific to a particular traffic assignment run
   * are prefixed with the exact same iteration string, i.e.  {@code [i=<id> ]}
   * 
   * @param iterationIndex the iteration index
   * @return iteration prefix
   */  
  public static String iterationPrefix(int iterationIndex) {
    return surroundWithBrackets(String.format("" +
        "iteration: %d", iterationIndex));
  }  
  
  /** create a string that states if item is activated or deactivated based and provide the simple class name
   * @param item to (de)activate
   * @param activate indicate to activate or deactive
   * @return the string (de)activated :  {@code <simple class name>}
   */
  public static String logActiveStateByClassName(Object item, boolean activate) {
    return (activate ? "activated: " : "deactivated:") + item.getClass().getSimpleName();
  }
  
  /** create a string that gets the class simple name and surrounds them with brackets
   * @param item to to apply
   * @return the string  {@code [<class simple name>]}
   */
  public static String getClassNameWithBrackets(Object item) {
    return surroundWithBrackets(item.getClass().getSimpleName());
  }

  /** surround the string with repetitions of given character
   * 
   * @param theString to surround
   * @param c character to us
   * @param repeat num reptitions on either side
   * @return created string
   */
  public static String surround(String theString, char c, int repeat) {
    var sb = new StringBuilder();
    for(int i = 0 ; i < repeat ; i++) {
      sb.append(c);
    }
    sb.append(" ").append(theString).append(" ");
    for(int i = 0 ; i < repeat ; i++) {
      sb.append(c);
    }
    
    return sb.toString();
  }

  /**
   * Log severe message when null
   *
   * @param object to check
   * @param logger to use
   * @param message to log
   * @param arguments arguments of message
   * @return result of null test
   */
  public static boolean LogSevereIfNull(Object object, Logger logger, String message, Object... arguments){
    boolean testResult = object==null;
    if(testResult){
      logger.severe(String.format(message, arguments));
    }
    return testResult;
  }

  /**
   * Log fine message when null
   *
   * @param object to check
   * @param logger to use
   * @param message to log
   * @param arguments arguments of message
   * @return result of null test
   */
  public static boolean LogFineIfNull(Object object, Logger logger, String message, Object... arguments){
    boolean testResult = object==null;
    if(testResult){
      logger.fine(String.format(message, arguments));
    }
    return testResult;
  }

  /** create a header for a settings block
   *
   * @param title to use
   * @return formatted header
   */
  public static String settingsHeader(String title) {
    return surroundWithBrackets("Settings") + title;
  }

  /** create a section header within a settings block
   *
   * @param title to use
   * @param level indentation level to apply
   * @return formatted section header
   */
  public static String settingsSection(String title, int level) {
    return createIndentation(level) + surroundWithBrackets(title).trim();
  }

  /** create a key/value settings log entry
   *
   * @param label to use
   * @param value to log
   * @param level indentation level to apply
   * @return formatted key/value settings entry
   */
  public static String settingsValue(String label, Object value, int level) {
    return String.format("%s- %-" + SETTINGS_LABEL_WIDTH + "s : %s",
        createIndentation(level), label, Objects.toString(value, NOT_SET));
  }

  /** create a free-form settings log entry
   *
   * @param text to use
   * @param level indentation level to apply
   * @return formatted settings entry
   */
  public static String settingsEntry(String text, int level) {
    return createIndentation(level) + "- " + text;
  }

  /** create a mapping settings log entry
   *
   * @param from mapping source label
   * @param to mapping target value
   * @param level indentation level to apply
   * @return formatted mapping settings entry
   */
  public static String settingsMapping(String from, Object to, int level) {
    return String.format("%s- %-" + SETTINGS_LABEL_WIDTH + "s -> %s",
        createIndentation(level), from, Objects.toString(to, NOT_SET));
  }

  /** The values of a setting as logged: {@link #NONE} when there are none, such as no nodes excluded
   *
   * @param values of the setting
   * @return the values, or NONE when empty
   */
  public static Object noneIfEmpty(Collection<?> values) {
    return values.isEmpty() ? NONE : values;
  }

  /** The entries of a setting as logged: {@link #NONE} when there are none, such as no overrides
   *
   * @param entries of the setting
   * @return the entries, or NONE when empty
   */
  public static Object noneIfEmpty(Map<?, ?> entries) {
    return entries.isEmpty() ? NONE : entries;
  }
/** log the given warning message if predicate holds
   *
   * @param <T> type of test object to aply predicate to
   * @param logger the logger to use
   * @param message to log if not too close to bounding box
   * @param testObject to test on
   * @param predicate to use
   * @return result of predicate
   */
  public static <T> boolean logWarningIf(Logger logger, String message, T testObject, Predicate<T> predicate) {
    boolean testResult = predicate.test(testObject);
    if(testResult) {
      logger.warning(message);
    }
    return testResult;
  }

  }
