package org.goplanit.utils.misc;

import java.io.*;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.Scanner;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Logger;

import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.resource.ResourceUtils;
import org.xml.sax.InputSource;

/**
 * Lightweight File utilities
 * 
 * @author markr
 *
 */
public class FileUtils {
  
  /** logger to use */
  private static final Logger LOGGER = Logger.getLogger(FileUtils.class.getCanonicalName());
  
  /** dot character */
  public static final String DOT = ".";
  
  /** zip extension without dot */
  public static final String ZIP = "zip";
  
  /** Default constructor. */
  public FileUtils() {
  }

  /** Collect the extension of a file. In case the file is hidden (starts with "." it does not count as extension)
   * 
   * @param file the file to get it from
   * @return the extension, if it does not exist return empty string
   */
  public static String getExtension(File file) {
    return getExtension(file.getName());
  }

  /**
   * Collect the extension of a file name. In case the file is hidden (starts with "." it does not count as extension)
   *
   * @param fileName the file name to get it from
   * @return the extension, if it does not exist return empty string
   */
  public static String getExtension(String fileName) {
    if(fileName.lastIndexOf(DOT) != -1 && fileName.lastIndexOf(DOT) != 0) {
      return fileName.substring(fileName.lastIndexOf(DOT)+1);
    }else {
      return "";
    }
  }
  
  /** Collect all files from a directory with the given extension
   * 
   * @param pathToDir path to dir
   * @param fileExtension the file extension, e.g. ".xml"
   * @return the list of files that match this extension in the dir
   */
  public static File[] getFilesWithExtensionFromDir(final String pathToDir, final String fileExtension){
    PlanItRunTimeException.throwIf(StringUtils.isNullOrBlank(pathToDir),
            "Path directory is null or blank when collecting files");
    PlanItRunTimeException.throwIf(StringUtils.isNullOrBlank(fileExtension),
            "File extension to use is null or blank when collecting files from directory");
    
    /* the dir */
    File directoryPath = new File(pathToDir);
    PlanItRunTimeException.throwIf(!directoryPath.isDirectory(),
            String.format("%s is not a valid directory",directoryPath ));
    
    /* the filter */
    FilenameFilter fileExtensionFilter = new FilenameFilter(){
       public boolean accept(File dir, String name) {
          String lowercaseName = name.toLowerCase();
          if (lowercaseName.endsWith(fileExtension)) {
             return true;
          } else {
             return false;
          }
       }
    };

    /* collect matches */
    return directoryPath.listFiles(fileExtensionFilter);
  }
  
  
  /** Extract the file name without the extension, i.e. remove the last part of the string after the last "." encountered
   * 
   * @param fileName to use
   * @return fileName without extension
   */
  public static String getFileNameWithoutExtension(final String fileName) {
    if(fileName!= null && fileName.contains(".")) {
      return fileName.substring(0, fileName.lastIndexOf('.'));      
    }
    return fileName;
  }
  
  /** Call the callback for each file in the directory provided
   * 
   * @param pathToDir to check
   * @param callBack to use no each file found in dir
   */
  public static void callForEachFileIn(final String pathToDir, final Consumer<File> callBack) {
    if(pathToDir==null) {
      return;
    }
    if(callBack == null) {
      LOGGER.warning(String.format("No callback provided for any file in %s",pathToDir));
    }
    File[] filesInDir = Objects.requireNonNull(new File(pathToDir).listFiles());
    for (File file : filesInDir) {
      callBack.accept(file);
    } 
  }

  /** Create from URL given it is a local file
   * 
   * @param url to use
   * @return file
   */
  public static File create(URL url) {
    
    if(UrlUtils.isLocal(url)) {
      try {
        return new File(url.toURI());
      }catch(URISyntaxException e) {
        LOGGER.warning(String.format("Unable to convert URL %s to file", url));
      }
    }
    
    return null;
  }

  /**
   * Take file string from input and construct File from it
   *
   * @param inputFile to use
   * @return file created
   */
  public static File resolveFileFromAbsoluteOrRelativeString(String inputFile) {
    File theFile = null;

    try {
      theFile = new File(inputFile);
      if (theFile.exists()) {
        return theFile.getCanonicalFile();
      }
    }catch (Exception e){
      // fall through
    }

    // try to load it as a classpath resource
    URL resourceUrl = UrlUtils.createFromLocalPathOrResource(inputFile);
    if (resourceUrl != null) {
      try {
        return new File(resourceUrl.toURI());
      } catch (URISyntaxException e) {
        // fallback below
      }

      try {
        return new File(resourceUrl.getFile()).getCanonicalFile();
      }catch(Exception e){
        //File not constructed
        throw new PlanItRunTimeException("File could not be created from: " + resourceUrl.getFile());
      }
    }else{
      // file does not exist, but we can still create file instance
      return theFile;
    }
  }

  /**
   * A path given as text, read against a folder when it is relative, and normalised. An absolute path stays as it is.
   * For example, against the folder {@code C:\config}, {@code data/x.pbf} gives {@code C:\config\data\x.pbf} and
   * {@code D:\maps\x.pbf} stays {@code D:\maps\x.pbf}. Useful when a file names other files relative to itself, so
   * the file and what it names can be moved together.
   *
   * @param path the text of the path
   * @param folder to read a relative path against
   * @return the path, normalised; the file need not exist
   * @throws java.nio.file.InvalidPathException when the text cannot be a path, such as text holding a character no
   *     path can hold
   */
  public static Path resolveAgainstFolder(String path, Path folder) {
    return folder.resolve(path).normalize();
  }
  
  /** Delete a directory by providing a file that represents a directory. In which case
   * we recursively delete all files in the directory and then the directory itself.
   * 
   * @param directoryToDelete the directory to delete
   * @return success of deletion
   */
  public static boolean deleteDirectory(final File directoryToDelete) {
    if(!directoryToDelete.isDirectory()) {
      return false;          
    }
    
    File[] filesInDir = directoryToDelete.listFiles();
    if(filesInDir != null){
        for (File file : filesInDir) {
          if(file.isDirectory()) {
            deleteDirectory(file);
          }else {
            file.delete();
          }
        }
    }
    return directoryToDelete.delete();
  }

  /**
   * Given a location, construct input source, its reader open on the file until the caller closes it
   *
   * @param filePath to use
   * @param charSetEncoding to apply
   * @return created input source
   * @throws FileNotFoundException thrown if error
   * @throws UnsupportedEncodingException  thrown if error
   */
  public static InputSource getFileContentAsInputSource(
          String filePath, String charSetEncoding) throws FileNotFoundException, UnsupportedEncodingException {

    File file = new File(filePath);
    InputStream inputStream= new FileInputStream(file);
    Reader reader = new InputStreamReader(inputStream, charSetEncoding);
    InputSource is = new InputSource(reader);
    is.setEncoding(charSetEncoding);
    return is;
  }

  /**
   * Construct a string based on the file contents, closing the file once read
   *
   * @param filePath to use
   * @param charSetEncoding to apply
   * @return created string representation
   * @throws IOException thrown if error
   */
  public static String parseFileContentAsString(String filePath, String charSetEncoding) throws IOException {
    // input source
    InputSource is = getFileContentAsInputSource(filePath, charSetEncoding);

    // convert to string
    StringBuilder stringBuilder = new StringBuilder();
    try (Reader r = is.getCharacterStream()) {
      int c;
      while ((c = r.read()) > -1)
        stringBuilder.appendCodePoint(c);
    }
    return stringBuilder.toString();
  }

  /**
   * Construct a string based on the file contents in UTF8 character encouding
   *
   * @param filePath to use
   * @return created string representation
   * @throws IOException thrown if error
   */
  public static String parseUtf8FileContentAsString(String filePath) throws IOException {
    return parseFileContentAsString(filePath, "UTF8");
  }

  /**
   * Parse a file by means of a lambda function that is passed in. The wrappr method simply creates the
   * Scanner resource and closes it after completion and takes care of any exceptions thrown during parsing
   *
   * @param fileToParse the file to parse using the scanner
   * @param scannerConsumer functionality applied to the created scanner
   */
  public static void wrapFileScanner(File fileToParse, Consumer<Scanner> scannerConsumer){

    // wrap
    try (Scanner scanner = new Scanner(fileToParse)) {

      // delegate
      scannerConsumer.accept(scanner);

    }catch (final Exception e) {
      LOGGER.severe(e.getMessage());
      e.printStackTrace();
      throw new PlanItRunTimeException(String.format("Error when parsing file %s", fileToParse.toString()),e);
    }
  }

  /**
   * Parse a file by means of a lambda function that is passed in. The wrapper method creates the
   * Scanner resource and closes it after completion and takes care of any exceptions thrown during parsing.
   *
   * @param <T> type of result
   * @param fileToParse the file to parse using the scanner
   * @param scannerWithResult functionality applied to the created scanner, return the result
   * @return result
   */
  public static <T> T wrapFileScannerWithResult(File fileToParse, Function<Scanner, T> scannerWithResult){

    // wrap
    try (Scanner scanner = new Scanner(fileToParse)) {
      // delegate
      return scannerWithResult.apply(scanner);
    }catch (final Exception e) {
      LOGGER.severe(e.getMessage());
      e.printStackTrace();
      throw new PlanItRunTimeException(String.format("Error when parsing file %s", fileToParse.toString()),e);
    }
  }

  /**
   * Create the folders a file is to be written in, when they are not there yet
   *
   * @param file to be written
   * @throws IOException when a folder cannot be created
   */
  public static void createParentDirectories(Path file) throws IOException {
    var parent = file.toAbsolutePath().getParent();
    if (parent != null) {
      Files.createDirectories(parent);
    }
  }

  /**
   * Write the text to a file, as UTF-8, creating the folders of the file when they are not there
   *
   * @param file to write
   * @param text to write
   * @return the file
   * @throws IOException when a folder or the file cannot be written
   */
  public static Path writeStringCreatingParentDirectories(Path file, String text) throws IOException {
    createParentDirectories(file);
    return Files.writeString(file, text);
  }

  /**
   * Convenience method to create directories from provided string if they do not exist. In case
   * of an IO exception a warning is issued and exception is caught
   *
   * @param outputDirectory to create if needed
   * @return true if directory already existed of exists after creation, false otherwise
   */
  public static boolean createDirectoryFrom(String outputDirectory) {
    try {
      var outputDir = Paths.get(outputDirectory);
      Files.createDirectories(outputDir);
      return Files.exists(outputDir);
    } catch (IOException e) {
      LOGGER.warning("Unable to create directory " + outputDirectory);
    }
    return false;
  }
}
