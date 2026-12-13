package org.goplanit.utils.misc;

import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.resource.ResourceUtils;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.logging.Logger;

/** Utilities to deal with Java URL instances
 *   
 * @author markr
 *
 */
public class UrlUtils {
  
  /** the logger */
  private static final Logger LOGGER = Logger.getLogger(UrlUtils.class.getCanonicalName());

  
  /** file protocol string */
  public static final String PROTOCOL_FILE = "file";

  
  /** Default constructor. */
  public UrlUtils() {
  }

  /** Test if URL is local, i.e. a local file or directory 
   * 
   * @param url to verify
   * @return true when local, false otherwise
   */
  public static boolean isLocal(URL url) {
    try {
      String scheme = url.getProtocol();
      return !hasHost(url) && PROTOCOL_FILE.equalsIgnoreCase(scheme);
    }catch(Exception e) {
      LOGGER.severe(String.format("Unable to verify if URL %s is local", url != null ? url.toString() : ""));
      return false;
    }      
  }
  
  /** Test if URL is an existing local file, its path read as {@link #asLocalPath(URL)} does, so on any system and with
   * escaped characters such as a space
   *
   * @param url to verify
   * @return true when a local file, false otherwise
   */
  public static boolean isLocalFile(URL url) {
    if (!isLocal(url)) {
      return false;
    }
    var localPath = asLocalPath(url);
    return localPath != null && Files.isRegularFile(localPath);
  }
  
  /** Test if URL is a local file
   * 
   * @param url to verify
   * @return true when local, false otherwise
   */
  public static boolean isLocalDirectory(URL url) {
    if(!isLocal(url)) {
      return false;
    }
    Path localPath = asLocalPath(url);
    return localPath != null && localPath.toFile().isDirectory();
  }
  
  /** Test if URL is a local file
   * 
   * @param url to verify
   * @return true when local, false otherwise
   */
  public static boolean isLocalZipFile(URL url) {
    return isLocalFile(url) && url.getFile().endsWith(FileUtils.DOT+FileUtils.ZIP);
  }   

  /** Verify if the URL has a host specified
   * 
   * @param url to check
   * @return true when host present, false otherwise
   */
  public static boolean hasHost(URL url) {
    String host = url.getHost();
    return host != null && !"".equals(host);
  }

  /** Construct a URL based on a given a location either local or not. If fails throw PLANit run time exception
   *
   * @param path to convert
   * @return URL representation
   */
  public static URL createFrom(String path) {
    try {
      return new URI(path).toURL();
    } catch (Exception ignored) {
    }

    /* try again, now as local file or resource rather than web based */
    URL result = null;
    try {
      result = createFromLocalPathOrResource(path);
    }catch (Exception e) {
    }
    return result;
  }
  
  /** Construct a URL based on a given local (possibly relative) file location and include full path in the URL if
   * found
   * 
   * @param path to convert
   * @return URL representation
   */
  public static URL createFromLocalAbsoluteOrRelativePath(String path) {
    return createFromLocalAbsoluteOrRelativePath(Paths.get(path));
  }
  
  /** Construct a URL based on a given local (possibly relative) file location and include full path in the URL if
   * found
   * @param path to convert
   * @return URL representation
   */
  public static URL createFromLocalAbsoluteOrRelativePath(Path path) {
    try {
      return path.toUri().toURL();
    } catch (MalformedURLException e) {
      LOGGER.severe(String.format("Unable to create URL from Path %s", path));
    }
    return null;
  }

  /** Construct a URL based on a given (local) path for a resource that should exist. If it does not exist
   * this will fail
   *
   * @param path to convert
   * @return URL representation
   */
  public static URL createFromLocalPathOrResource(String path) {
    /* attempt to create as if it is a local file */
    var asLocalFile = UrlUtils.createFromLocalAbsoluteOrRelativePath(path);
    if(asLocalFile!= null && UrlUtils.isLocalFile(asLocalFile)){
      return asLocalFile;
    }
    /* if not, it might be a resource, so then we try that instead */
    return ResourceUtils.getResourceUrl(path);
  }

  /** Construct a URL based on a given (local) path
   *
   * @param path to convert
   * @return URL representation
   */
  public static URL createFromLocalPathOrResource(Path path) {
    return createFromLocalPathOrResource(path.toString());
  }

  /** Append the given relative path to the URL. Implementation based on answer by Martin Senne via
   * https://stackoverflow.com/questions/7498030/append-relative-url-to-java-net-url
   * 
   * @param baseUrl base url
   * @param relativePath to append
   * @return combined URL
   */
  public static URL appendRelativePathToURL(URL baseUrl, String relativePath) {
    /*
      foo://example.com:8042/over/there?name=ferret#nose
      \_/   \______________/\_________/ \_________/ \__/
       |           |            |            |        |
    scheme     authority       path        query   fragment
       |   _____________________|__
      / \ /                        \
      urn:example:animal:ferret:nose

    see https://en.wikipedia.org/wiki/Uniform_Resource_Identifier
    */
    try {

        URI baseUri = baseUrl.toURI();

        String relPathToAdd = StringUtils.removeInitialStringWhenPresent(relativePath, "/");
        String pathWithoutTrailingSlash = StringUtils.removeEndingStringWhenPresent(baseUri.getPath(), "/");
        String combinedRawPath = pathWithoutTrailingSlash + "/" + relPathToAdd;

        return new URI(baseUri.getScheme(),baseUri.getAuthority(),combinedRawPath,baseUri.getQuery(),
                baseUri.getFragment()).toURL();
    } catch (Exception e) {
      LOGGER.warning(String.format("Unable to append relativePath %s to base URL %s",
              relativePath != null ? relativePath : "", baseUrl!=null ? baseUrl.toString() : ""));
    }
    return null;
  }
  

  /** converts to a Path. Has the benefit compared to using getPath() on the URL directly that this
   * removes the preceding slash for local files, e.g. instead of getting "/C:/something" we obtain 
   * "C:/something" which can be used directly as a local path or file etc.
   * 
   * @param url to convert to path
   * @return created path, null if not possible
   */
  public static Path asLocalPath(URL url){
    Path localPath = null;
    try{
      localPath = Paths.get(url.toURI());      
    }catch(Exception e) {
      LOGGER.warning(String.format("Unable to convert URL %s to local path", url!=null ? url.toString() : ""));
    }
    return localPath;
  }

  /**
   * Converts to a local path, as {@link #asLocalPath(URL)} does, refusing a URL that is no local file or folder, such as
   * {@code asLocalPathOrThrow(inputSource, "Zones are read from a local file only, not from %s")}
   *
   * @param url to convert to path
   * @param messageFormat of the refusal, with {@code %s} for the URL
   * @return the path
   * @throws PlanItRunTimeException when the URL is no local file or folder
   */
  public static Path asLocalPathOrThrow(URL url, String messageFormat) {
    var localPath = asLocalPath(url);
    PlanItRunTimeException.throwIfNull(localPath, messageFormat, url);
    return localPath;
  }
}
