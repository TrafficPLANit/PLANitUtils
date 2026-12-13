package org.goplanit.utils.time;

import java.time.*;
import java.util.GregorianCalendar;
import java.util.concurrent.TimeUnit;

/**
 * Local time utilities
 */
public class LocalTimeUtils {

  /** the time of each second of the day, made on first use, so the times of a demand share few objects */
  private static final LocalTime[] TIME_BY_SECOND_OF_DAY = new LocalTime[(int) TimeUnit.DAYS.toSeconds(1)];

  /** total seconds in the day, 86400 */
  public static final long SECONDS_IN_DAY = TimeUnit.DAYS.toSeconds(1);

  /** Default constructor. */
  public LocalTimeUtils() {
  }

  /**
   * Create gregorian calendar from time only, supplementing date to now and default time zone
   *
   * @param localTime to convert
   * @return gregorian calendar
   */
  public static GregorianCalendar toGregorianCalendar(LocalTime localTime){
    return GregorianCalendar.from(toZonedDateTime(localTime));
  }

  /**
   * Create LocalDateTime from time only, supplementing date to now()
   *
   * @param localTime to convert
   * @return gregorian calendar
   */
  public static LocalDateTime toLocalDateTime(LocalTime localTime){
    return localTime.atDate(LocalDate.now());
  }

  /**
   * Create ZonedDateTime from time only, supplementing date to now() and zone to default time zone
   *
   * @param localTime to convert
   * @return zoned date time
   */
  public static ZonedDateTime toZonedDateTime(LocalTime localTime){
    return toLocalDateTime(localTime).atZone(ZoneId.systemDefault());
  }

  /**
   * Verify if a start-end time in LocalTime is valid for a time period that may wrap around a day, e.g., a period
   * running not from midnight to midnight but from, say, 3:00AM to 2:59AM the next day. Then a start time of 4AM and an
   * end time of 2AM is valid, although not in chronological order within the day. If the period does not wrap around,
   * the normal rule of start time before end time applies
   *
   * @param timePeriodStartTime to use as reference
   * @param timePeriodEndTime to use as reference
   * @param startTime start time of to check combination start-end time
   * @param endTime end time of to check combination start-end time
   * @return true when valid, false otherwise
   */
  public static boolean isValidOrderForWrapAroundDayAnchors(
      LocalTime timePeriodStartTime, LocalTime timePeriodEndTime, LocalTime startTime, LocalTime endTime){

    boolean withinPeriodIndividually = isValidForWrapAroundDayAnchors(timePeriodStartTime, timePeriodEndTime, startTime) &&
    isValidForWrapAroundDayAnchors(timePeriodStartTime, timePeriodEndTime, endTime);
    if(!withinPeriodIndividually){
      return withinPeriodIndividually;
    }

    if(timePeriodStartTime.isBefore(timePeriodEndTime)){
      // no wrap around --> check order
      return !endTime.isBefore(startTime);
    }

    // wrap around case 1--> |---e--->*---*------s------>|
    boolean case1 = !startTime.isBefore(timePeriodEndTime) && !endTime.isAfter(timePeriodEndTime);
    // wrap around case 2--> |------>*---*------s----e-->|
    boolean case2 = !startTime.isBefore(timePeriodStartTime) && !endTime.isBefore(startTime);
    // wrap around case 3--> |--s--e-->*---*------------>|
    boolean case3 =
        !startTime.isAfter(timePeriodEndTime) && !endTime.isBefore(startTime) && !endTime.isAfter(timePeriodEndTime);
    return case1 || case2 || case3;

  }

  /**
   * Verify if a given time in LocalTime is valid given we are working with a time period that may wrap around
   * a day, e.g., the period does not run from midnight-midnight but we have a period from let's say 7:00AM-2:00AM the
   * next day. In such case a time of 1AM is valid, but 5 AM is not.
   *
   * @param timePeriodStartTime to use as reference
   * @param timePeriodEndTime to use as reference
   * @param timeToCheck time to check
   * @return true when valid, false otherwise
   */
  public static boolean isValidForWrapAroundDayAnchors(
      LocalTime timePeriodStartTime, LocalTime timePeriodEndTime, LocalTime timeToCheck){
    boolean refBeforeOrAtEndTime = !timeToCheck.isAfter(timePeriodEndTime);
    boolean refAfterOrAtStartTime = !timeToCheck.isBefore(timePeriodStartTime);
    if(timePeriodStartTime.isBefore(timePeriodEndTime)){
      // no wrap around --> normal check
      return refAfterOrAtStartTime && refBeforeOrAtEndTime;
    }else{
      // wrap around --> before end time (so between 0-end), or after start (between start-0)
      return refAfterOrAtStartTime || refBeforeOrAtEndTime;
    }

  }

  /**
   * Express a time as the number of seconds elapsed since a wrap-around day anchor, i.e. the start of a period
   * that need not begin at midnight. For an anchor of 3AM a time of 2AM yields 23 hours rather than a negative
   * result, placing it on the following day as intended.
   *
   * @param anchorStartTime start of the period to measure from
   * @param timeToConvert time to express relative to the anchor
   * @return seconds elapsed since the anchor, always in [0, SECONDS_IN_DAY)
   */
  public static long secondsFromWrapAroundDayAnchor(LocalTime anchorStartTime, LocalTime timeToConvert) {
    return Math.floorMod((long) timeToConvert.toSecondOfDay() - anchorStartTime.toSecondOfDay(), SECONDS_IN_DAY);
  }

  /**
   * Same as {@link #secondsFromWrapAroundDayAnchor(LocalTime, LocalTime)}, with control over how a time equal to
   * the anchor is read. Such a time both opens and closes the period, which is only decidable from context, so the
   * caller states which reading applies.
   *
   * @param anchorStartTime start of the period to measure from, when null there is no period and the seconds of
   *                        day are returned as they are
   * @param timeToConvert time to express relative to the anchor
   * @param anchorClosesPeriod when true a time equal to the anchor yields a full day, being the end of the period,
   *                           when false it yields zero, being its start. Ignored without an anchor, since then
   *                           there is no period to close
   * @return seconds elapsed since the anchor, in [0, SECONDS_IN_DAY] when the anchor closes the period and in
   *         [0, SECONDS_IN_DAY) otherwise
   */
  public static long secondsFromWrapAroundDayAnchor(
      LocalTime anchorStartTime, LocalTime timeToConvert, boolean anchorClosesPeriod) {
    if (anchorStartTime == null) {
      return timeToConvert.toSecondOfDay();
    }
    long elapsedSeconds = secondsFromWrapAroundDayAnchor(anchorStartTime, timeToConvert);
    return elapsedSeconds == 0 && anchorClosesPeriod ? SECONDS_IN_DAY : elapsedSeconds;
  }

  /**
   * Same as {@link #secondsFromWrapAroundDayAnchor(LocalTime, LocalTime, boolean)}, but only when the result does
   * not fall before an earlier measure taken from the same anchor, so a series of times can be checked for being
   * non-decreasing. A null time carries no information and leaves the earlier measure untouched. Once the period is
   * under way a time landing on the anchor closes it rather than opening it.
   *
   * @param anchorStartTime start of the period to measure from, may be null in which case no wrap around occurs
   * @param timeToConvert time to express relative to the anchor, may be null
   * @param previousElapsedSeconds elapsed seconds of the most recent time measured from the same anchor
   * @return seconds elapsed since the anchor, or -1 when the time falls before the earlier measure
   */
  public static long secondsFromWrapAroundDayAnchorIfNotBefore(
      LocalTime anchorStartTime, LocalTime timeToConvert, long previousElapsedSeconds) {

    if (timeToConvert == null) {
      return previousElapsedSeconds;
    }

    long elapsedSeconds =
        secondsFromWrapAroundDayAnchor(anchorStartTime, timeToConvert, previousElapsedSeconds > 0);
    return elapsedSeconds < previousElapsedSeconds ? -1 : elapsedSeconds;
  }

  /**
   * Convert seconds from midnight to a LocalTime, wrapping around the day for values at or beyond 24 hours
   * (e.g. 97200, i.e. 27:00, becomes 03:00) and for negative values. The same second of the day gives the same
   * instance.
   *
   * @param secondsFromMidnight to convert, may exceed a day or be negative
   * @return corresponding LocalTime on a standard clock face
   */
  public static LocalTime ofSecondOfDayWrapped(long secondsFromMidnight) {
    int secondOfDay = (int) Math.floorMod(secondsFromMidnight, SECONDS_IN_DAY);
    var time = TIME_BY_SECOND_OF_DAY[secondOfDay];
    if (time == null) {
      time = LocalTime.ofSecondOfDay(secondOfDay); // two threads may each make one, equal and immutable
      TIME_BY_SECOND_OF_DAY[secondOfDay] = time;
    }
    return time;
  }

  /**
   * Formats raw total seconds into an unbounded HH:mm:ss string, allowing hours to safely exceed
   * 24 (e.g., 97198 becomes "26:59:58").
   *
   * @param totalSeconds raw duration or wall-clock offset in seconds
   * @return a zero-padded formatted time string
   */
  public static String formatHhMmSs(long totalSeconds) {
    if (totalSeconds < 0) {
      throw new IllegalArgumentException("Time in seconds cannot be negative: " + totalSeconds);
    }
    long hours = totalSeconds / 3600;
    long minutes = (totalSeconds % 3600) / 60;
    long seconds = totalSeconds % 60;
    return String.format("%02d:%02d:%02d", hours, minutes, seconds);
  }


}
