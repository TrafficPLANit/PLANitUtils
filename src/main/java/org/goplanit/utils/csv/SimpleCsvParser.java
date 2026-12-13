package org.goplanit.utils.csv;

import org.goplanit.utils.misc.FileUtils;
import org.goplanit.utils.misc.Triple;

import java.util.List;
import java.util.Scanner;

import static org.goplanit.utils.misc.FileUtils.resolveFileFromAbsoluteOrRelativeString;

/**
 * Simple CSV parser, used in one of three ways:
 * <ul>
 *   <li>parse the contents to memory via parse()</li>
 *   <li>extend the class and parse with hook methods to override via parseWithHooks()</li>
 *   <li>use the class directly with consumers as callbacks via parseWithCallBacks()</li>
 * </ul>
 */
public class SimpleCsvParser{

  private String filePath;

  private String separator;

  private boolean hasHeaderRow;

  private boolean hasHeaderColumn;

  /**
   * Actual parser using provided callback. In case header col or row are not present, the callback is still invoked
   * for completeness albeit with null parameter.
   *
   * @param scanner to extract content from file
   * @param callbacks to apply
   */
  private void parseInternalWithCallBacks(Scanner scanner, SimpleCsvParserCallBacks callbacks) {
    boolean firstRow = true;
    while (scanner.hasNextLine()) {
      String currLine = scanner.nextLine();
      String[] splitCurrLine = currLine.split(separator);

      boolean skipRowForContent = false;
      if (firstRow) {
        callbacks.numColumnsCallback(splitCurrLine.length);
        callbacks.headerRowCallback(hasHeaderRow() ? splitCurrLine : null);
        skipRowForContent = hasHeaderRow();
        firstRow = false;
      }

      if (!skipRowForContent) {
        String[] withoutColHeader = splitCurrLine;
        if (hasHeaderColumn()) {
          String headerColEntry = splitCurrLine[0];
          callbacks.headerColEntryCallback(headerColEntry);
          withoutColHeader = new String[splitCurrLine.length - 1];
          System.arraycopy(splitCurrLine, 1, withoutColHeader, 0, withoutColHeader.length);
        }else {
          callbacks.headerColEntryCallback(null);
        }
        callbacks.contentRowCallback(withoutColHeader);
      }
    }
  }

  /**
   * Constructor
   * @param filePath to use
   * @param separator to use
   * @param hasHeaderRow to use
   * @param hasHeaderColumn to use
   */
  private SimpleCsvParser(String filePath, String separator, boolean hasHeaderRow, boolean hasHeaderColumn){
    this.filePath = filePath;
    this.separator = separator;
    this.hasHeaderRow = hasHeaderRow;
    this.hasHeaderColumn = hasHeaderColumn;
  }

  /**
   * Parse contents in raw memory form.
   *
   * @param scanner to use
   * @return triple containing [header column entries, header row entries, value content: values as string array per
   * row]
   */
  protected Triple<List<String>, String[], List<String[]>> parseToMemory(Scanner scanner) {
    var callBacks = new SimpleCsvParserCallbacksImpl();
    parseWithCallbacks(callBacks);
    return Triple.of(callBacks.getParsedHeaderColumn(), callBacks.getParsedHeaderRow(), callBacks.getParsedContent());
  }

  /**
   * Use this method when custom parsing of various aspects is required. Use callback interface implementation
   * to do so
   *
   * @param scanner to use
   * @param callbacks to use
   */
  protected void parseWithCallbacks(Scanner scanner, SimpleCsvParserCallBacks callbacks){
    parseInternalWithCallBacks(scanner, callbacks);
  }

  /**
   * Default parser with "," as separator and assumed header row but no header column
   *
   * @param filePath to use
   * @return created parser
   */
  public static SimpleCsvParser createDefault(String filePath){
    return create(filePath, ",", true, false);
  }

  /**
   * Parser with separator provided but no headers
   *
   * @param filePath to use
   * @param separator to use
   * @return created parser
   */
  public static SimpleCsvParser createWithoutHeaders(String filePath, String separator){
    return create(filePath, separator, false, false);
  }

  /**
   * Parser with separator provided and a header row but no header column
   *
   * @param filePath to use
   * @param separator to use
   * @return created parser
   */
  public static SimpleCsvParser createWithHeaderRow(String filePath, String separator){
    return create(filePath, separator, true, false);
  }

  /**
   * Parser with separator provided and a header row but no header column
   *
   * @param filePath to use
   * @param separator to use
   * @param hasHeaderRow flag to indicate if it has a header row
   * @param hasHeaderColumn flag to indicate if it has a header col
   * @return created parser
   */
  public static SimpleCsvParser create(
          String filePath, String separator, boolean hasHeaderRow, boolean hasHeaderColumn){
    return new SimpleCsvParser(filePath, separator, hasHeaderRow, hasHeaderColumn);
  }

  /**
   * Parse the CSV. If no headers exist then the corresponding entry in the result will be null, e.g., first and or
   * second component of triple returned.
   *
   * @return triple containing
   * [header column entries, header row entries, value content: values as string array per row]
   */
  public Triple<List<String>, String[], List<String[]>> parse(){
    return FileUtils.wrapFileScannerWithResult(
            resolveFileFromAbsoluteOrRelativeString(filePath), this::parseToMemory);
  }

  /**
   * Use this method when custom parsing of various aspects is required. Use callback interface implementation
   * to do so
   *
   * @param callbacks to use
   *
   */
  public void parseWithCallbacks(SimpleCsvParserCallBacks callbacks){
    FileUtils.wrapFileScanner(
            resolveFileFromAbsoluteOrRelativeString(filePath),
            scanner -> parseWithCallbacks(scanner, callbacks));
  }

  // Getter/Setters

  /**
   * Path of the file to parse
   *
   * @return file path
   */
  public String getFilePath() {
    return filePath;
  }

  /**
   * Set the path of the file to parse
   *
   * @param filePath to use
   */
  public void setFilePath(String filePath) {
    this.filePath = filePath;
  }

  /**
   * Separator between the entries of a row
   *
   * @return separator
   */
  public String getSeparator() {
    return separator;
  }

  /**
   * Set the separator between the entries of a row
   *
   * @param separator to use
   */
  public void setSeparator(String separator) {
    this.separator = separator;
  }

  /**
   * Check if the first row is a header row
   *
   * @return true when it has a header row, false otherwise
   */
  public boolean hasHeaderRow() {
    return hasHeaderRow;
  }

  /**
   * Set if the first row is a header row
   *
   * @param hasHeaderRow flag to indicate if it has a header row
   */
  public void setHasHeaderRow(boolean hasHeaderRow) {
    this.hasHeaderRow = hasHeaderRow;
  }

  /**
   * Check if the first column is a header column
   *
   * @return true when it has a header column, false otherwise
   */
  public boolean hasHeaderColumn() {
    return hasHeaderColumn;
  }

  /**
   * Set if the first column is a header column
   *
   * @param hasHeaderColumn flag to indicate if it has a header col
   */
  public void setHasHeaderColumn(boolean hasHeaderColumn) {
    this.hasHeaderColumn = hasHeaderColumn;
  }
}
