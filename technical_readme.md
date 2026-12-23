# Settings files: how the YAML and the annotations work together

This readme is for developers who add or change the settings of a PLANit converter, its readers and writers. It
explains how a YAML settings file maps onto settings classes, which annotations do that, how files are read and
written, and which checks keep the two in step. To use a converter's settings files, see the "Settings files" section
of that converter's README.

The code lives in `org.goplanit.utils.settings` and its `annotations` package. Each class's javadoc gives its full
contract. This readme shows how the parts fit together. Its examples use an example converter reading a network,
zoning and demands from text files, with classes such as `ExampleNetworkReaderSettings`. These classes are made up for
this readme; the settings of every converter follow the same pattern.

## 1. A settings file

A settings file is a YAML file holding the settings of one converter's reader or writer. For example, the example
network reader's settings for a city's network:

```yaml
planitExampleReaderSettings: 1
inputSource: ../../city/city_network.txt
network:
  nodeCoordinateFile: ../../city/city_nodes.txt
  sourceCrs: EPSG:26971
  speedUnits: MILES_H
```

The words used in the rest of this readme:

- **Header**: the first line, `planitExampleReaderSettings: 1`. It names the kind of settings and the version of their
  keys. A file with another header is refused before any key is read.
- **Key**: one setting with its value, such as `speedUnits: MILES_H`. A key's name is the Java name of the setting.
- **Top level**: the keys directly under the header, not indented, such as `inputSource`.
- **Section**: a key whose value is a group of keys, such as `network:`. A section holds the settings of one reader or
  writer, or nested settings inside them.
- **Source**: one file, or text given in code (`SettingsSource.ofFile`, `SettingsSource.ofText`).

Settings are made from a list of sources, applied in order, so a later file changes what an earlier one set. This is
called stacking. A file with only `network:` and `speedUnits: KM_H` stacked after the one above changes the speed unit
only.

A file can name the files stacked before it itself, at its top level beside the header, under `settingsFiles`: one
path or a list of paths. The named files apply first, in the order listed, then the file's own keys, so the file
changes only what differs. Here, the file above, saved as `city_reader.yaml`, with kilometres per hour:

```yaml
planitExampleReaderSettings: 1
settingsFiles: city_reader.yaml
network:
  speedUnits: KM_H
```

A named file starts with the same header and can name files itself. A file naming, directly or through others, a file
being read is refused. Settings written out hold the values, never `settingsFiles`, and no settings class may declare
a key or section by that name. Stacking a list of files is still possible, but a file naming its files says in one
place what is read.

A relative path in a file is read against the folder of that file, so a file and the data it names move together.

## 2. From the file to the code

The loader knows no settings class. Each settings class says what its file looks like by annotating its own methods,
so the keys follow from the code. The loader fills the settings by calling the annotated methods, as code would. The
writer writes them out through the annotated getters.

| Part of the file | Annotation | Where it goes |
|---|---|---|
| Header line | `@SettingsHeader(key, version)` | the class shared by all the settings with that header |
| Top-level section | `@SettingsSection(key, level, description)` | a settings class filling that section |
| Section inside a section | `@SettingsSection(key, level, description)` | the getter of the nested settings |
| Key | `@SettingsWrite(key, level, description, effect, formerKeys)` | the one method the key is written through |
| Reading a key back | `@SettingsRead(key)` | the getter giving the key's whole value |
| Nested settings by file or inline keys | `@NestedSettingsKey(key, level, description)` | their getter |
| Top-level value only a constructor takes | `@SettingsTopLevelValue(key, description)` | each constructor parameter |

### Keys

A key needs a write method and a read method with the same key name. From the example network reader:

```java
@SettingsWrite(key = "speedUnits", level = SettingsKeyLevel.STANDARD,
    description = "The unit of the speeds of the network file")
public void setSpeedUnits(SpeedUnits speedUnits)

@SettingsRead(key = "speedUnits")
public SpeedUnits getSpeedUnits()
```

`speedUnits: MILES_H` in a file then calls `setSpeedUnits(SpeedUnits.MILES_H)`. The loader works out the type to make
from the method's parameter types: text, numbers, booleans, enum constants, lists, maps, `URL`s and paths. A value it
cannot make, such as text for a number, is reported as a problem with the file and the key.

The other attributes:

- `description`: one sentence, written beside the key when settings are written out. It is kept in the annotation
  because javadoc is not there at run time. Write it for a user, not a developer.
- `level`: how often users need the key: `STANDARD`, `COMMON`, `UNCOMMON` or `RARE`. It orders the keys when settings
  are written out, the standard ones first. It changes nothing about reading.
- `effect`: how the key changes the settings (section 3). Replacing by default.
- `formerKeys`: names the key had before. They are still read, with a warning giving the current name.

### Sections

A settings class filling a top-level section carries `@SettingsSection` on the class:

```java
@SettingsSection(key = "network", level = SettingsKeyLevel.STANDARD,
    description = "The settings of reading the network")
public class ExampleNetworkReaderSettings extends ExampleNetworkReaderYamlKeyedSettings
```

Settings held inside other settings become a section inside a section by putting `@SettingsSection` on their getter.
The getter gives the nested settings themselves, not a copy, so the section's keys change the settings that are used.

Settings that fill no section, such as a writer with one kind of output, have every key at the top level of their file.

### The header and top-level keys

`@SettingsHeader` goes on the class every settings of one converter and direction extend, such as
`ExampleReaderSettings` for the example network, zoning and demands readers. It is inherited, so it is given once.

When the class giving the header fills no section itself, the keys it declares sit at the top level and apply to every
section. `inputSource` is declared on `ExampleReaderSettings`, so in the example above it sits at the top level. One
file naming the network file then serves both the network and the zoning reader, which both read it. Inside
`network:`, `inputSource` is no key.

### Values only a constructor takes

Some values can only be given to a constructor, such as a country whose defaults the settings start from. Each
parameter of that one constructor carries `@SettingsTopLevelValue`:

```java
public ExampleNetworkSettings(
    @SettingsTopLevelValue(key = "country", description = "The country whose defaults apply") String countryName)
```

A file with `country: Australia` at its top level makes the settings with this constructor. A file without it uses the
constructor taking nothing. These values are read before the rest of the file.

### Values with a converter of their own

A value of a type that is neither one value made from text nor a small section of keys gets a
`SettingsValueConverter`. It turns the raw value read from the file (text, a list, or keys with values) into the type
and back. PLANitUtils ships three:

- `DurationWithUnitSettingsConverter`: `capacityPeriod: {value: 1, unit: HOUR}`;
- `CoordinateSettingsConverter`: a location by its coordinates;
- `PolygonSettingsConverter`: an area, such as a bounding box.

A converter is registered on the converter's schema (section 5), and then makes the value of every key whose method
takes that type.

### Overrides with a reason

A key correcting the input data can take a `UserOverride`, such as the kind of a traffic signal by node id, in a
network reader's `intersections` section. The file then gives either the value alone or the value with its reason,
which is kept and logged:

```yaml
trafficSignalKindOverrides:
  123: RAMP_METER
  456: {value: CROSSING_SIGNAL, reason: "checked on site 2026-10-30"}
```

## 3. How a key changes the settings

The `effect` of `@SettingsWrite` says whether the write method takes the whole value or one entry at a time:

| Effect | In a file | Calls |
|---|---|---|
| `REPLACE` | `maximumJoiningReachMeters: 60` | `setMaximumJoiningReachMeters(60)` |
| `ADD_EACH` | `excludedIds: [7, 9]` | `excludeId(7)`, `excludeId(9)` |
| `REMOVE_EACH` | `modes-: [bus, tram]` | `deactivateMode("bus")`, `deactivateMode("tram")` |
| `PUT_EACH` | `trafficSignalKindOverrides: {123: RAMP_METER}` | `overrideTrafficSignalKind(123, RAMP_METER)` |

A list can be given whole (`types: [...]`), or changed with `+` (add these) and `-` (remove these) after its name, such
as `types-: [cycleway, footway]`. This lets a stacked file change a list without repeating it.

Stacked files rely on the effect: a later file's replacing key wins, while the entries of an adding key add up.

Within one source the keys apply in the order written, so a later key wins, as a later call does in code. There are
three fixed points:

- values a constructor takes come first;
- the forms of one list stay together: the whole list, then its `-` form, then its `+` form;
- sections come after the keys beside them, so general settings apply before the particular ones below them.

## 4. Methods that are not keys

Every public method that changes settings carries exactly one of four annotations. `SettingsCoverage` checks this from
each converter's tests, so a new setting cannot be left out of the files unnoticed.

- `@SettingsWrite`: the method is a key (section 2).
- `@CoveredBySettingsKey("key")`: the method writes the same state as a key in another form. For example, the example
  network reader's `setCapacityPeriod(Number, TimeUnit)` is covered by the key `capacityPeriod`, which takes a
  `DurationWithUnit`. A file offers each change one way only.
- `@DelegatedToSyncedInternalSettingsKeys("key")`: the method sets the same key on all the nested settings, such as
  one output folder for every writer an intermodal writer holds. The file gives that key at its top level instead.
- `@NoSettingsKey(reason = "...")`: the method stays out of the files on purpose, such as `reset()` or a method taking
  a function.

A method changes settings when it returns nothing, or takes arguments and returns its settings as a fluent setter does.
A method that only reads, such as a lookup or `shallowClone()`, needs none.

The check finds these annotations by a mark on their definition (`@MarksMethodChangingSettings`, and
`@MarksGetterOfNestedSettings` for getters of nested settings), not by a list. A new annotation of either kind carries
the mark, and the check takes it into account.

## 5. Making settings from files

### The schema

A `SettingsSchema` lists the settings classes filling the top-level sections of one converter's files, one schema per
converter and direction. It also registers the value converters. Each converter keeps its schema in a holder class:

```java
public final class ExampleReaderSettingsSchema {
  public static final SettingsSchema SCHEMA = new SettingsSchema(List.of(new DurationWithUnitSettingsConverter()),
      ExampleNetworkReaderSettings.class, ExampleZoningReaderSettings.class, ExampleDemandsReaderSettings.class);
}
```

The schema lives apart from the header class because it lists the section classes, which extend the header class. A
section is found from the class of the settings filled, so code never names a section. For that, no section class may
extend another.

### `createFromYaml`

Every settings class filling a section has a public static `createFromYaml`:

```java
public static ExampleNetworkReaderSettings createFromYaml(List<SettingsSource> sources) {
  return new SettingsYamlLoader(ExampleReaderSettingsSchema.SCHEMA, sources)
      .create(ExampleNetworkReaderSettings.class);
}
```

so code writes `ExampleNetworkReaderSettings.createFromYaml(List.of(SettingsSource.ofFile(file)))`. Java cannot demand a
static method through an interface, so `SettingsCoverage#findSettingsClassesWithoutCreateFromYaml` reports a class
without one. Settings made in code keep their public constructors and setters, and code changing settings made from
files afterwards wins.

### Problems

Loading is strict. Every source is checked, every problem is kept with its source and the path of its key, such as
`zoning.speedUnits`, and all are thrown together in one `ProblemsRunTimeException` once every source is done, so a user
fixes every mistake in one go. The kinds are in `SettingsProblemKind`: a file not read, a missing or wrong header, an
unknown version, an unknown or duplicate key, a value of the wrong type, an unknown enum value, a value both added and
removed, a value the settings refuse, and a file naming itself through others. A key given by a former name is a
warning, not a problem (`SettingsYamlLoader#getWarnings`).

YAML is read by `SimpleYamlReader`, which gives every value as text and refuses YAML tags. So `NO` is never read as
false, and no Java object is ever made from a file.

## 6. Nested settings in files of their own

### Intermodal settings

An intermodal reader or writer holds the settings of several readers or writers, such as a network and a zoning
writer. Its class fills the section `intermodal`, and each getter of nested settings carries `@NestedSettingsKey`.
From the example intermodal writer:

```java
@NestedSettingsKey(key = "zoning", level = SettingsKeyLevel.STANDARD,
    description = "The settings of the zoning writer: a settings file relative to this file, "
        + "its keys, or a list of both")
public ExampleZoningWriterSettings getZoningSettings()
```

The key takes:

- **a file**: `zoning: zoning_writer.yaml`. The file starts with the same header and is read as the zoning settings
  would be on their own;
- **inline keys**: `zoning: {removeDanglingZones: false}`, as the zoning section of a file of its own would hold them;
- **a list of both**: applied in the order listed, as stacked sources are, so a later entry wins.

The intermodal file's top level gives the keys the nested settings share, such as `inputSource`, and applies each to
every one of them. A value a constructor takes, such as a country, sits at the intermodal file's top level too. A named
file may give it again only with the same value.

For example, the example intermodal reader's file. Its network takes inline keys and then a file of corrections to
the data, and its zoning comes from a file of its own:

```yaml
planitExampleReaderSettings: 1
country: Australia
inputSource: city_network.txt
intermodal:
  network:
    - nodeCoordinateFile: city_nodes.txt
      modes-: [bus]
      types-: [cycleway, footway]
    - network_corrections.yaml
  zoning: zoning_reader.yaml
```

Another file stacked after it changes only what differs, here adding the buses back:

```yaml
planitExampleReaderSettings: 1
intermodal:
  network:
    modes+: [bus]
```

A file naming, directly or through others, the file that names it is refused.

### A section in a file of its own

A section takes what a key giving nested settings takes: a file, its keys inline, or a list of both. A file a section
names starts with the header and holds the section's keys at its top level, as they would be given inline, so one file
can serve every section holding those keys. Such a file is part of a settings file, not one on its own: given by itself
as the settings of a reader or writer it is refused, because its keys are not keys of the top level. It is read only
through a section naming it. Its header is there so a file of other settings, or of another version, is refused.

For example, the example network writer and the example plans writer both map modes, in their sections `network` and
`plans`, and name one file for it:

```yaml
# mode_mappings.yaml
planitExampleWriterSettings: 1
modeMappings: {BUS: transit, CAR: car, PEDESTRIAN: walk}
```

```yaml
# network_writer.yaml
planitExampleWriterSettings: 1
network: [mode_mappings.yaml, {writeLinkLengths: true}]
```

```yaml
# plans_writer.yaml
planitExampleWriterSettings: 1
plans: mode_mappings.yaml
```

A key in the file that the section does not hold is a problem naming the file and the key. A file a nested key names
is different: it holds the whole layout of those nested settings, header, top level and section, as they would be on
their own, because they are the settings of another object.

### Nested settings of another converter

Nested settings can belong to another converter, with a header of their own. Their settings class then gives its own
schema (`YamlWriteSettingsSupport#getSettingsSchema()`), and the named file is read with that schema. For example, the
example demands reader's settings name the network and zoning reader files of another converter, whose network and
zoning the demands are read onto:

```yaml
planitExampleReaderSettings: 1
inputSource: city_demands.txt
demands:
  network: other_reader_travel_zones.yaml
  zoning: other_reader_travel_zones.yaml
```

where `other_reader_travel_zones.yaml` is an ordinary reader file of that other converter:

```yaml
planitOtherReaderSettings: 1
inputSource: travel_zones
```

So the same file also serves the other converter's reader on its own.

Their keys can also be given inline, as a file of their own holds them below its header: its top-level keys and its
sections. Nested settings of the same converter, such as those of an intermodal reader, take only their section's keys
inline, as the file holding them gives the keys at the top level; nested settings of another converter take the
top-level keys too, as nothing else gives them:

```yaml
planitExampleReaderSettings: 1
inputSource: city_demands.txt
demands:
  network:
    inputSource: travel_zones
  zoning: other_reader_travel_zones.yaml
```

## 7. Writing settings out

Settings implementing `YamlWriteSettingsSupport` write themselves to a file:

```java
settings.writeToYamlFile(Path.of("defaults.yaml"), SettingsFileContentType.ALL_KEYS, true, true);
```

- `ALL_KEYS` writes every key at its current value; `KEYS_DIFFERING_FROM_DEFAULTS` writes only the choices made.
  Either file read back gives the same settings.
- With descriptions (the first `true`), each section starts with its description, each level has a heading, and each
  key has its description above it, with the values an enum takes. A key with no value is written commented out, so
  removing the `#` puts it in the right place.
- With defaults (the second `true`), a replacing key whose value differs from fresh settings gets a last line
  `# Default: ...` in its description.

New settings written with `ALL_KEYS`, descriptions and defaults give every key with its default and description, which
is the best starting point for a new file. For example, the start of the example network reader's file:

```yaml
# The kind of these settings and the version of their keys
planitExampleReaderSettings: 1
# --- standard ---
# The network file to read, such as city_network.txt, as a path relative to this settings file or a URL
# inputSource:
network:
  # The settings of reading the network
  # --- standard ---
  # The unit of the speeds of the network file
  # Values: KM_H, M_SEC, MILES_H, FEET_MIN
  speedUnits: KM_H
```

Keys are ordered by level, then by the class declaring them (a base class before its subclasses), then by name. This is
also the order nested sections apply in when read.

Intermodal settings are written as one file when every nested settings has the same top-level values: the shared keys
once at the top, each nested settings' keys inline. Otherwise each nested settings gets a file of its own next to the
intermodal file, named after it and the key, such as `zoning: intermodal_zoning.yaml` in `intermodal.yaml`.

Written as one file, a fifth argument `true`, every nested settings gives its keys inline, so the file holds every key
and names no other file:

```java
settings.writeToYamlFile(Path.of("defaults.yaml"), SettingsFileContentType.ALL_KEYS, true, false, true);
```

Nested settings of another converter then give their keys inline as a file of their own holds them (section 6). Nested
settings of the same converter that differ from the others at the top level cannot be written as one file, as the file
has one top level: the writer throws rather than lose a value. Each converter's full defaults files are written this
way (section 9).

A key renamed gets a last line `# Former names: ...` in its description, the names in its `formerKeys`, still read.

## 8. Keeping the keys on a class of their own

A settings class with many methods for code only, such as setters taking text or a number and a unit apart, keeps its
keys on a class of their own, its YAML keyed class, which it extends. One class then shows everything a file can say
about the settings:

```java
public abstract class ExampleNetworkReaderYamlKeyedSettings extends ExampleReaderSettings   // the keys only
public class ExampleNetworkReaderSettings extends ExampleNetworkReaderYamlKeyedSettings      // plus methods for code
```

Four static checks in `SettingsCoverage` keep the split as keys are added, given each settings class with its YAML
keyed class:

- each settings class extends its YAML keyed class directly;
- no settings class declares a key or section itself;
- no settings class overrides a key or section, as that would hide the annotations;
- a YAML keyed class has no public method besides its keys, sections, `reset()` and `logSettings(int)`.

`SettingsCoverage#findYamlKeyedSplitProblems` runs all four, each problem found preceded by the rule it breaks.

A settings class with few methods for code needs no split.

## 9. The tests every converter has

**A coverage test** runs the checks of `SettingsCoverage` on the converter's settings classes. The example
converter's:

```java
private static final SettingsCoverage COVERAGE = SettingsCoverage.of(
    ExampleNetworkReaderSettings.class, ExampleZoningReaderSettings.class, ExampleDemandsReaderSettings.class);

assertEquals(List.of(), COVERAGE.findUnmarkedMethodsChangingSettings());
assertEquals(List.of(), COVERAGE.findUnmarkedGettersOfNestedSettings());
assertEquals(List.of(), COVERAGE.findKeysWithoutRead());
assertEquals(List.of(), COVERAGE.findUnknownCoveringKeys());
assertEquals(List.of(), COVERAGE.findSettingsClassesWithoutCreateFromYaml(ExampleReaderSettingsSchema.SCHEMA));

private static final Map<Class<?>, Class<?>> YAML_KEYED_CLASS_BY_SETTINGS_CLASS = Map.of(
    ExampleNetworkReaderSettings.class, ExampleNetworkReaderYamlKeyedSettings.class,
    ExampleDemandsReaderSettings.class, ExampleDemandsReaderYamlKeyedSettings.class);

assertEquals(List.of(), SettingsCoverage.findYamlKeyedSplitProblems(YAML_KEYED_CLASS_BY_SETTINGS_CLASS));
```

The last check is for converters with YAML keyed classes (section 8).

**A settings files test** compares settings with kept files, two for each kind of settings:

- `..._every_key_not_default.yaml`, in `src/test/resources/settings`: every key at a value other than its default;
- `..._defaults.yaml`, the full defaults file, in `src/main/resources/settings/defaults/converter/reader` or `writer`,
  so it ships in the jar: new settings written with every key, with descriptions, as one file. There is one for each
  reader and writer settings file the converter takes, the intermodal ones included, named after the converter and
  the reader or writer, such as `osm_network_reader_defaults.yaml` or `planit_io_intermodal_writer_defaults.yaml`. The
  PLANit website's settings reference is made from them.

`SettingsYamlAssertionUtils`, shipped in PLANitUtils' main code for every converter's tests, does the comparing:

- `assertFileWrittenAgainBySettingsMadeFromIt`: settings made from a file write the same file again;
- `assertFileWrittenBySettingsAtTheirDefaults`: new settings write the full defaults file, as one file, and so do
  settings made from it;
- `assertResetGivesSettingsAsMadeNew`: `reset()` gives settings equal to new ones;
- `assertThrowsSettingsProblems` and `assertThrowsOneSettingsProblem`: a mistake in a file gives the problems expected,
  checked by their kind and the path of the key, never by the message text.

So a key added, renamed, or given another default or description fails a test until the kept files are updated. That
is on purpose: the kept files show every change to a converter's files in the diff.

## 10. Checklists

### Adding a key

1. Add the write method with `@SettingsWrite` (key, level, description, and an effect when it is not a replace) and its
   getter with `@SettingsRead`. With a YAML keyed class, both go there.
2. A convenience for code setting the same state gets `@CoveredBySettingsKey`.
3. A value of a type with no converter yet: add a `SettingsValueConverter` and register it on the schema.
4. Make sure `reset()` puts the key back to its default.
5. Run the converter's coverage and settings files tests. Update the kept files to what the test writes, and check the
   diff shows only the new key.
6. Renaming a key: keep the old name in `formerKeys`, so existing files still load.

### Adding settings files to a converter

1. Put `@SettingsHeader` on the class all its settings of one direction extend, and implement
   `YamlWriteSettingsSupport` there, its `getSettingsSchema()` giving the schema.
2. Put `@SettingsSection` on each settings class filling a top-level section, and on the getters of nested sections.
3. Annotate every public method changing settings (sections 2 and 4). Keys shared by every section go on the header
   class, so they sit at the top level.
4. Add the schema holder class, and a static `createFromYaml` on each section class.
5. With an intermodal reader or writer: its class fills `intermodal`, with `@NestedSettingsKey` on each getter of
   nested settings.
6. Add the coverage test, the settings files test and the kept files, a full defaults file for each reader and writer
   settings file, the intermodal ones included.
7. Add a "Settings files" section to the converter's README, listing the full defaults files.

## Where to read more

Each class's javadoc gives its full contract:

- `annotations/package-info.java`: how the annotations work together;
- `SettingsYamlLoader`: reading, order of application, problems;
- `SettingsYamlWriter`: what is written and in which order;
- `SettingsSchema`, `SettingsSource`, `SettingsValueConverter`, `YamlWriteSettingsSupport`;
- `SettingsCoverage` and `org.goplanit.utils.test.SettingsYamlAssertionUtils`: the checks.
