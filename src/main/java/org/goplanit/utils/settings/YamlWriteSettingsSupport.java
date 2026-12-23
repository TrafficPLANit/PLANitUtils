package org.goplanit.utils.settings;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Settings that have settings files: they give the layout of those files, and can write themselves to one
 * <p>
 * For example, settings whose class implements it, with {@code getSettingsSchema()} giving
 * {@code new SettingsSchema(ExampleNetworkSettings.class)}, write every option at its default with its description
 * with
 * </p>
 * <pre>
 * new ExampleNetworkSettings().writeToYamlFile(Path.of("defaults.yaml"), SettingsFileContentType.ALL_KEYS, true);
 * </pre>
 * <p>
 * It exists so that settings read from settings files can also be written to one, to see every option with its value
 * and description, to start a file from, or to keep the choices made in a run, by code that does not know their
 * layout. It is separate from what the settings are for, such as the settings of a converter, so settings without
 * settings files do not have it, and writing them out cannot be asked for.
 * </p>
 *
 * @author markr
 */
public interface YamlWriteSettingsSupport {

  /**
   * The layout of the settings files of these settings, as {@link SettingsYamlLoader} reads them
   *
   * @return the schema
   */
  public abstract SettingsSchema getSettingsSchema();

  /**
   * Write these settings to a settings file, in the layout {@link #getSettingsSchema()} gives, and each of the nested
   * settings whose settings file a key names to a file of its own next to it, named after the file followed by the key,
   * such as {@code intermodal_network.yaml} next to {@code intermodal.yaml}
   *
   * @param file to write
   * @param content which keys to write
   * @param withDescriptions true to write the description of each section and key, and a heading per level, as
   *     comments; false for no comment at all
   * @throws IOException when the file cannot be written
   */
  public default void writeToYamlFile(Path file, SettingsFileContentType content, boolean withDescriptions)
      throws IOException {
    writeToYamlFile(file, content, withDescriptions, false);
  }

  /**
   * Write these settings to a settings file, as {@link #writeToYamlFile(Path, SettingsFileContentType, boolean)}
   * does, with the default of each key in its description where the key's value differs from it, such as
   * <pre>
   * # The unit of the speeds of the network file
   * # Values: KM_H, M_SEC, MILES_H, FEET_MIN
   * # Default: KM_H
   * speedUnits: MILES_H
   * </pre>
   * <p>
   * The default is that of fresh settings made with the same values at the top level, such as the country, written as
   * the key's value would be, on one line. Only a key replacing one value gets it: a number, a text, an enum value or a
   * small section, not a list or a map. A key at its default gets none, so in a file of every key the keys without a
   * default are those at their default.
   * </p>
   *
   * @param file to write
   * @param content which keys to write
   * @param withDescriptions true to write the description of each section and key, and a heading per level, as
   *     comments; false for no comment at all
   * @param withDefaultsInDescriptions true to give the defaults in the descriptions; only with the descriptions
   * @throws IOException when the file cannot be written
   */
  public default void writeToYamlFile(
      Path file,
      SettingsFileContentType content,
      boolean withDescriptions,
      boolean withDefaultsInDescriptions) throws IOException {
    writeToYamlFile(file, content, withDescriptions, withDefaultsInDescriptions, false);
  }

  /**
   * Write these settings to a settings file, as {@link #writeToYamlFile(Path, SettingsFileContentType, boolean,
   * boolean)} does, as one file when asked for: no key names another file, every nested settings is written under its
   * key with the keys a file of its own would hold, as the full defaults files shipped with each converter are, such as
   * <pre>
   * planitActivitySimReaderSettings: 1
   * inputSource: ...
   * network:
   *   # The settings of the PLANit network reader: ...
   *   syncXmlIdsToIds: false
   * </pre>
   *
   * @param file to write
   * @param content which keys to write
   * @param withDescriptions true to write the description of each section and key, and a heading per level, as
   *     comments; false for no comment at all
   * @param withDefaultsInDescriptions true to give the defaults in the descriptions; only with the descriptions
   * @param oneFile true to write one file, false to write nested settings not sharing the values at the top level to
   *     files of their own next to it
   * @throws IOException when the file cannot be written
   * @throws IllegalStateException as one file, when nested settings filling a section differ at the top level, so one
   *     file cannot hold them
   */
  public default void writeToYamlFile(
      Path file,
      SettingsFileContentType content,
      boolean withDescriptions,
      boolean withDefaultsInDescriptions,
      boolean oneFile) throws IOException {
    new SettingsYamlWriter(getSettingsSchema(), this, content, withDescriptions, withDefaultsInDescriptions, file,
        oneFile).write();
  }
}
