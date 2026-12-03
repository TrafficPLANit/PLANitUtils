package org.goplanit.utils;

import org.goplanit.utils.settings.SettingsFileContentType;
import org.goplanit.utils.settings.SettingsSource;
import org.goplanit.utils.settings.YamlWriteSettingsSupport;
import org.goplanit.utils.unit.DurationWithUnit;
import org.goplanit.utils.unit.Unit;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests of {@link YamlWriteSettingsSupport}: settings that have settings files write one, with a file of its own for
 * each of the nested settings they hold, which the loader reads back, on the settings classes of
 * {@link SettingsTestFixtures}
 *
 * @author markr
 */
public class YamlWriteSettingsSupportTest extends SettingsTestFixtures {

  /** Settings that have settings files write one holding the key changed, which the loader reads back */
  @Test
  public void settingsFileWrittenAndReadBack() throws IOException {
    var settings = new TestValueTypeSettings();
    settings.setTimePeriodDuration(DurationWithUnit.of(30, Unit.MINUTE));
    var file = tempDir.resolve("settings.yaml");
    settings.writeSettingsFile(file, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, false);
    assertEquals("planitValueTypeTestSettings: 1\ntimePeriodDuration: {value: 30.0, unit: MINUTE}\n",
        Files.readString(file));

    var readBack =
        createFromSources(settings.getSettingsSchema(), TestValueTypeSettings.class, SettingsSource.ofFile(file));
    assertEquals(DurationWithUnit.of(30, Unit.MINUTE), readBack.getTimePeriodDuration());
  }

  /**
   * Settings holding nested settings write their file naming the file of the nested settings, and that file next to
   * it, named after the file naming it followed by the key, holding the key changed, which the loader reads back
   */
  @Test
  public void nestedSettingsWrittenNextToTheFileNamingThem() throws IOException {
    var settings = new TestFlatHolderSettings();
    settings.getNetwork().setFileName("roads.xml");
    var file = tempDir.resolve("holder.yaml");
    settings.writeSettingsFile(file, SettingsFileContentType.KEYS_DIFFERING_FROM_DEFAULTS, false);
    assertEquals("planitFlatTestSettings: 1\nnetwork: holder_network.yaml\nzoning: holder_zoning.yaml\n",
        Files.readString(file));
    assertEquals("planitFlatTestSettings: 1\nfileName: roads.xml\n",
        Files.readString(file.resolveSibling("holder_network.yaml")));

    var readBack =
        createFromSources(settings.getSettingsSchema(), TestFlatHolderSettings.class, SettingsSource.ofFile(file));
    assertEquals("roads.xml", readBack.getNetwork().getFileName());
  }
}
