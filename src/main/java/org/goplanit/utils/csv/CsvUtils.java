package org.goplanit.utils.csv;

import java.util.stream.Stream;

/**
 * Rules of the CSV format, as PLANit's CSV writers follow them
 * <p>
 * A value written to a CSV row must not break the row: a value holding the separator, a double quote or a line break
 * is enclosed in double quotes, each double quote inside it escaped by another double quote, as RFC 4180 has it. That
 * rule is about the format, not about one writer, so it is kept here for any code writing CSV text.
 * </p>
 *
 * @author markr
 */
public final class CsvUtils {

  /** Not instantiable */
  private CsvUtils() {
  }

  /**
   * The text enclosed in double quotes, each double quote inside it escaped by preceding it with another double quote,
   * as RFC 4180 has CSV write a value: {@code say "hi"} gives {@code "say ""hi"""}
   *
   * @param text to enclose
   * @return the text enclosed in double quotes
   */
  public static String encloseInDoubleQuotesEscapingDoubleQuotes(String text) {
    return "\"" + text.replace("\"", "\"\"") + "\"";
  }

  /**
   * The text as it is to appear in a CSV row with the given separator: enclosed in double quotes, each double quote
   * inside it escaped by another ({@link #encloseInDoubleQuotesEscapingDoubleQuotes(String)}), when it holds the
   * separator, a double quote, or a CR or LF line break; otherwise as it is. For example, with the separator
   * {@code ,}, {@code a,b} gives {@code "a,b"} and {@code a;b} stays {@code a;b}
   *
   * @param text to write
   * @param separator between the values of a row
   * @return the text as it is to appear in the row
   */
  public static String encloseInDoubleQuotesIfNeeded(String text, String separator) {
    return Stream.of(separator, "\"", "\n", "\r").anyMatch(text::contains) ?
        encloseInDoubleQuotesEscapingDoubleQuotes(text) : text;
  }
}
