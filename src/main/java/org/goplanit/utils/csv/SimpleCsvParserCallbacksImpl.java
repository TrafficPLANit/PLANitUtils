package org.goplanit.utils.csv;

import java.util.ArrayList;
import java.util.List;

/**
 * Implementation of SimpleCsvParserCallBacks. To be used in Conjunction with
 * SimpleCsvParser
 *
 * @author markr
 */
public class SimpleCsvParserCallbacksImpl implements SimpleCsvParserCallBacks{

  private String[] headerRow;
  private List<String> headerColumn = null;
  private  List<String[]> content = new ArrayList<>(100);

  /** Default constructor. */
  public SimpleCsvParserCallbacksImpl() {
  }

  @Override
  public void numColumnsCallback(int numColumns) {

  }

  @Override
  public void headerRowCallback(String[] headerRow) {
    this.headerRow = headerRow;
  }

  @Override
  public void headerColEntryCallback(String headerColEntry) {
    if(headerColEntry!=null) {
      if (headerColumn == null) {
        headerColumn = new ArrayList<>(100);
      }
      headerColumn.add(headerColEntry);
    }
  }

  @Override
  public void contentRowCallback(String[] contentRow) {
    content.add(contentRow);
  }

  /**
   * Header row parsed, null when there is none
   *
   * @return header row
   */
  public String[] getParsedHeaderRow() {
    return headerRow;
  }

  /**
   * Header column entries parsed, null when there are none
   *
   * @return header column entries
   */
  public List<String> getParsedHeaderColumn() {
    return headerColumn;
  }

  /**
   * Content rows parsed, excluding header row and header column
   *
   * @return content rows
   */
  public List<String[]> getParsedContent() {
    return content;
  }
}
