package org.goplanit.utils;

import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.misc.UriUtils;
import org.goplanit.utils.misc.UrlUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of {@link UriUtils}, and of {@link UrlUtils} turning a URL into a local path and finding a local file
 *
 * @author markr
 */
public class UriUtilsTest {

  /** folder to read paths against */
  @TempDir
  public Path tempDir;

  /** Text with a scheme is a URI, taken as written, also when the scheme is not a known protocol */
  @Test
  public void testUriWithScheme() {
    assertEquals(URI.create("https://example.org/x.pbf"),
        UriUtils.fromUriOrPath("https://example.org/x.pbf", tempDir));
    assertEquals(URI.create("nosuch://x"), UriUtils.fromUriOrPath("nosuch://x", tempDir));
  }

  /** Text without a scheme is a path, read against the folder when relative */
  @Test
  public void testRelativePath() {
    assertEquals(tempDir.resolve("data/x.pbf").toUri(), UriUtils.fromUriOrPath("data/x.pbf", tempDir));
  }

  /** An absolute path with a drive letter, as in C:/data, is a path, not a URI with scheme C */
  @Test
  public void testDriveLetterIsAPath() {
    var absolute = tempDir.resolve("y.pbf").toAbsolutePath();
    var withForwardSlashes = absolute.toString().replace('\\', '/');
    assertEquals(absolute.toUri(), UriUtils.fromUriOrPath(withForwardSlashes, Path.of("unused")));
  }

  /** Without a folder, a relative path is read against the working folder */
  @Test
  public void testRelativePathWithoutFolder() {
    assertEquals(Path.of("").toAbsolutePath().resolve("data/x.pbf").toUri(),
        UriUtils.fromUriOrPath("data/x.pbf"));
  }

  /** A URL of a local file gives its path, and a URL of no local file is refused */
  @Test
  public void testUrlAsLocalPathOrThrow() throws MalformedURLException {
    var file = tempDir.resolve("x.tntp");
    assertEquals(file, UrlUtils.asLocalPathOrThrow(file.toUri().toURL(), "File %s is not local"));
    assertThrows(PlanItRunTimeException.class,
        () -> UrlUtils.asLocalPathOrThrow(new URL("https://example.org/x.tntp"), "File %s is not local"));
  }

  /**
   * A local file is found by its URL, and by its absolute path given as text, on any system and with a space in a
   * folder name, as in {@code C:/my data/x.osm} or {@code /home/my data/x.osm}
   */
  @Test
  public void testLocalFileFoundByUrlAndAbsolutePath() throws IOException {
    var file = Files.createDirectories(tempDir.resolve("my data")).resolve("x.osm");
    Files.writeString(file, "<osm/>");
    assertTrue(UrlUtils.isLocalFile(file.toUri().toURL()));

    var url = UrlUtils.createFrom(file.toAbsolutePath().toString());
    assertNotNull(url);
    assertEquals(file, UrlUtils.asLocalPath(url));
  }
}
