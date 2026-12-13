package org.goplanit.utils.settings.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A key giving nested settings, on their getter: its value is the path of a settings file the nested settings are
 * filled from, the keys of their section given inline, or a list of both
 * <p>
 * For example, on the getter of the nested zoning settings of intermodal settings:
 * </p>
 * <pre>
 * &#64;NestedSettingsKey(key = "zoning", level = SettingsKeyLevel.STANDARD,
 *     description = "The settings of the zoning writer")
 * public ExampleZoningWriterSettings getZoningSettings()
 * </pre>
 * <p>
 * intermodal settings filling the section {@code intermodal}, a file holding
 * </p>
 * <pre>
 * planitExampleWriterSettings: 1
 * intermodal:
 *   zoning: zoning_writer.yaml
 * </pre>
 * <p>
 * fills the zoning settings the getter gives from {@code zoning_writer.yaml}, a relative path read against the folder
 * of the file naming it, as the zoning settings would be filled from that file on their own. The named file starts
 * with the same header. Given a map in place of the path, {@code zoning: {removeDanglingZones: false}}, the key fills
 * them with the keys of their section, as their section in a file of their own would; nested settings filling no
 * section take the keys of their file. Nested settings the key does not give keep their settings. The key sits where
 * the other keys of its class sit: inside the section of settings filling one, as here, and at the top level of
 * settings filling no section. A value the constructor of the nested settings takes, such as a country, is given where
 * the settings holding them are made; given again in a named file, it must be the same.
 * </p>
 * <p>
 * Settings filling a section that hold nested settings read with the same schema, as intermodal settings do, take the
 * keys their nested settings share at the top level of their own file, such as an output folder, and apply each to
 * every nested settings before the keys giving them, so one file can hold all of their settings
 * ({@code SettingsSchema#getSettingsTakingTopLevelKeysOf(Object)}). Written out, such settings give one file when their
 * nested settings share every value at the top level, each nested settings' keys inline, and a file per nested settings
 * otherwise.
 * </p>
 * <p>
 * Nested settings of another converter give their own schema ({@code YamlWriteSettingsSupport#getSettingsSchema()}),
 * of another header: a demands reader's settings naming the settings file of the zoning reader its demands are read
 * onto, for example. Their file then starts with that header, such as {@code planitExampleZoningReaderSettings: 1},
 * and is read and written with that schema, its sections and value converters, so the same file serves that converter
 * on its own.
 * </p>
 * <p>
 * The key also takes a list whose entries are each a path or inline keys, applied to the nested settings in the order
 * listed, as stacked sources are, so a later entry wins: with {@code zoning: [shared.yaml, {fileName: zones}]} the
 * keys several runs share can sit in one file, and what this run changes beside it. An entry of another kind is a
 * problem naming the key and the entry's index. Written out with a file per nested settings, settings name one file
 * for each of them, next to the file written and named after it followed by the key, such as
 * {@code example_zoning.yaml} for {@code example.yaml}.
 * </p>
 * <p>
 * Settings holding nested settings so have their settings in one file, with a file named only for what is shared or
 * swapped between runs, and the file of nested settings also serves those settings used on their own. A file naming,
 * directly or through others, the file that names it is refused, so files cannot name each other without end. The
 * getter takes no arguments and gives the nested settings themselves, not a copy, so the key changes the settings that
 * are used.
 * </p>
 *
 * @author markr
 */
@MarksGetterOfNestedSettings
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface NestedSettingsKey {

  /**
   * The key's name in a settings file, named after the nested settings, such as {@code zoning} for
   * {@code getZoningSettings}
   *
   * @return the name
   */
  public String key();

  /**
   * How often users need the key. It orders the keys of a file when settings are written out
   *
   * @return the level
   */
  public SettingsKeyLevel level();

  /**
   * What the key gives, in a sentence, written above the key when settings are written out as a file
   *
   * @return the description
   */
  public String description();
}
