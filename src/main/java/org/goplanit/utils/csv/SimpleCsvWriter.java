package org.goplanit.utils.csv;

import org.goplanit.utils.misc.FileUtils;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Simple CSV writer counterpart to {@link SimpleCsvParser}, writing a header row followed by any number of content
 * rows.
 * <p>
 * Values are enclosed in double quotes only when they contain the separator, a double quote, or a line break, each
 * double quote inside escaped by another double quote ({@link CsvUtils}). A value not enclosed that contains a
 * separator would silently shift every later column of that row, a fault that only shows when the file is read back
 * long after the run that wrote it.
 * </p>
 * <p>
 * When the content is available in full, {@link #write(Path, List, Collection)} writes the entire file in one call.
 * Otherwise create an instance and write rows as they are produced, in a try-with-resources block, as it holds an
 * open file handle.
 * </p>
 *
 * @author markr
 */
public class SimpleCsvWriter implements AutoCloseable {

  /** the underlying writer */
  private final BufferedWriter writer;

  /** separator between values */
  private final String separator;

  /** when true each value is inspected and enclosed in double quotes where needed, when false it is written as is */
  private final boolean encloseValuesIfNeeded;

  /** number of values each row is expected to hold, taken from the header */
  private final int numColumns;

  /**
   * Convert a value to its written form, enclosing it in double quotes when leaving it bare would corrupt the row
   *
   * @param value to convert, may be null
   * @return value as it is to appear in the file
   */
  private String toWrittenValue(final Object value) {
    if (value == null) {
      return "";
    }

    var asString = value.toString();
    return encloseValuesIfNeeded ? CsvUtils.encloseInDoubleQuotesIfNeeded(asString, separator) : asString;
  }

  /**
   * Constructor, creates the file and any missing parent directories and writes the header row
   *
   * @param filePath to write to
   * @param separator to use between values
   * @param encloseValuesIfNeeded when true values are inspected and enclosed in double quotes where needed, when false
   *     they are written as is
   * @param headers naming each column, also fixing how many values a row must hold
   */
  protected SimpleCsvWriter(
      final Path filePath, final String separator, final boolean encloseValuesIfNeeded, final String... headers) {
    Objects.requireNonNull(filePath, "file path is required to write a CSV file");
    if (headers == null || headers.length == 0) {
      throw new IllegalArgumentException("at least one header is required to write a CSV file");
    }
    this.separator = separator;
    this.encloseValuesIfNeeded = encloseValuesIfNeeded;
    this.numColumns = headers.length;

    try {
      FileUtils.createParentDirectories(filePath);
      this.writer = Files.newBufferedWriter(filePath, StandardCharsets.UTF_8);
      writeRow((Object[]) headers);
    } catch (IOException e) {
      throw new UncheckedIOException("unable to create CSV file " + filePath, e);
    }
  }

  /** separator used when none is provided */
  public static final String DEFAULT_SEPARATOR = ",";

  /** by default values are inspected and enclosed in double quotes where needed */
  public static final boolean DEFAULT_ENCLOSE_VALUES_IF_NEEDED = true;

  /**
   * Create a writer using the default separator
   *
   * @param filePath to write to
   * @param headers naming each column
   * @return created writer
   */
  public static SimpleCsvWriter create(final Path filePath, final String... headers) {
    return new SimpleCsvWriter(filePath, DEFAULT_SEPARATOR, DEFAULT_ENCLOSE_VALUES_IF_NEEDED, headers);
  }

  /**
   * Create a writer using the given separator
   *
   * @param filePath to write to
   * @param separator to use between values
   * @param headers naming each column
   * @return created writer
   */
  public static SimpleCsvWriter createWithSeparator(
      final Path filePath, final String separator, final String... headers) {
    return new SimpleCsvWriter(filePath, separator, DEFAULT_ENCLOSE_VALUES_IF_NEEDED, headers);
  }

  /**
   * Create a writer using the given separator, choosing whether values are inspected for characters that require
   * enclosing them in double quotes. Skipping the inspection is only safe where the content is known to contain none of
   * them
   *
   * @param filePath to write to
   * @param separator to use between values
   * @param encloseValuesIfNeeded when true values are inspected and enclosed in double quotes where needed, when false
   *     they are written as is
   * @param headers naming each column
   * @return created writer
   */
  public static SimpleCsvWriter createWithSeparator(
      final Path filePath, final String separator, final boolean encloseValuesIfNeeded, final String... headers) {
    return new SimpleCsvWriter(filePath, separator, encloseValuesIfNeeded, headers);
  }

  /**
   * Write an entire file in one call, i.e. create it, write the header row, write every content row and close it
   *
   * @param filePath to write to
   * @param headers naming each column
   * @param rows content, each row holding as many values as there are headers
   */
  public static void write(
      final Path filePath,
      final List<String> headers,
      final Collection<? extends Collection<?>> rows) {
    write(filePath, DEFAULT_SEPARATOR, DEFAULT_ENCLOSE_VALUES_IF_NEEDED, headers, rows);
  }

  /**
   * Write an entire file in one call, i.e. create it, write the header row, write every content row and close it
   *
   * @param filePath to write to
   * @param separator to use between values
   * @param encloseValuesIfNeeded when true values are inspected and enclosed in double quotes where needed, when false
   *     they are written as is
   * @param headers naming each column
   * @param rows content, each row holding as many values as there are headers
   */
  public static void write(
      final Path filePath,
      final String separator,
      final boolean encloseValuesIfNeeded,
      final List<String> headers,
      final Collection<? extends Collection<?>> rows) {
    Objects.requireNonNull(headers, "headers are required to write a CSV file");
    Objects.requireNonNull(rows, "rows are required to write a CSV file, provide an empty collection instead of null");

    try (var csvWriter = new SimpleCsvWriter(
        filePath, separator, encloseValuesIfNeeded, headers.toArray(new String[0]))) {
      for (var row : rows) {
        csvWriter.writeRow(row.toArray());
      }
    }
  }

  /**
   * Write a single row, converting each value via its string representation and treating a null as an empty value
   *
   * @param values to write, must match the number of headers the writer was created with
   */
  public void writeRow(final Object... values) {
    if (values == null || values.length != numColumns) {
      throw new IllegalArgumentException(String.format(
          "CSV row holds %d values while %d columns are defined",
          values == null ? 0 : values.length, numColumns));
    }

    var row = new StringBuilder();
    for (int index = 0; index < values.length; ++index) {
      if (index > 0) {
        row.append(separator);
      }
      row.append(toWrittenValue(values[index]));
    }

    try {
      writer.write(row.toString());
      writer.newLine();
    } catch (IOException e) {
      throw new UncheckedIOException("unable to write CSV row", e);
    }
  }

  /**
   * Collect the number of columns each row must hold
   *
   * @return number of columns
   */
  public int getNumColumns() {
    return numColumns;
  }

  /**
   * Close the underlying file
   */
  @Override
  public void close() {
    try {
      writer.close();
    } catch (IOException e) {
      throw new UncheckedIOException("unable to close CSV file", e);
    }
  }
}
