# hexcellular for NeoForge 26.3

**Unofficial port for Minecraft 26.3, NeoForge 26.3.0.98 through 26.3.0.102 and Java 25.** All credit for the original project goes to its original owners, authors and credited contributors. [Original project](https://github.com/miyucomics/hexcellular) · [Pinned source and original notices](https://github.com/miyucomics/hexcellular/tree/a5d5f63575fde1bf38bb272b61f71f30d063c872)

Please do not open pull requests on this fork. Send proposed changes for the original project to its maintainers under their contribution rules. Report problems specific to the NeoForge 26.3 port in this fork’s issue tracker when enabled. See the original material below for its authors, artist, translation, and contributor credits and relative asset links. Recorded attribution: Miyu (2026)

## Build the port

From the root of a local checkout of the `neoforge-26.3` branch, use JDK 25 and the Gradle wrapper in `port/`. Guide conversion also uses Python 3. The first build needs network access for the wrapper, plugins and ordinary Gradle dependencies.

Set `HEXPORT_MAVEN` to a Maven directory containing the exact paths and SHA-256 values in the [build-input lock](port/dependency-lock.json). Use the pinned Hex Casting JAR and POM and any additional files listed for this project. The historical HexPort-produced artifacts are currently available through the local build-input kit. A fresh checkout needs access to those exact files before it can build.

```sh
cd port
./gradlew "-PhexLocalMaven=${HEXPORT_MAVEN:?Set HEXPORT_MAVEN to the extracted maven directory}" :jar
```

In Windows PowerShell, run `cd port` followed by `.\gradlew.bat "-PhexLocalMaven=$env:HEXPORT_MAVEN" :jar`. The gameplay JAR appears in `port/build/libs/` relative to the repository root. Copy that JAR and its required mods into a fresh NeoForge 26.3.0.98 through 26.3.0.102 profile’s `mods/` directory.

### Required runtime dependencies

- Hex Casting `[1.0.0]`
- Kotlin for Forge `[6.4.0,)`

### Optional runtime integrations

No addon-specific optional loader dependencies are declared.

### Pinned local build and verification inputs

- `at.petrak.hexcasting:hexcasting:1.0.0+26.3.r34.e4eb6b46ee9b` (pinned-base)

## Notices

The original notice and upstream authoring files are retained at their original paths. The port build also carries the applicable project notice. The pinned upstream source remains at the repository root. The NeoForge 26.3 implementation, build, and guide inputs live in `port/`. [Port provenance](port/PORT-SOURCE.json)


## Original upstream documentation

# Hexcellular

Adds a fairly unbalanced form of iota storage called property iotas. These are essentially focuses inscribed into the fabric of the universe itself; they can be written to for very cheap and read from freely.

They can be used in many applications like avoiding the stack limit in long Hexes by offloading branches into properties, or to communicate between player-cast Hexes, casting devices, wisps, spell circles, and anything else that have an iota embedded. It can also be used to retain state, for example a casting device that increments a property in order to know how many times it has been cast and do something different each time.

As a fun bonus, all property names are generated to resemble toki pona words, including all the rules surrounding banned syllables and syllables proceding nasals, as well as the length of the property's name being weighted. Every property can be pronounced.

Also good as a learning reference for those looking to make an addon, with how relatively simple it is while still doing some powerful stuff with persistent state and a new iota type.

## Build inputs from public sources

To prepare the locked dependencies from public sources, use the [Hex Casting bootstrap](https://github.com/Dustin-Wleczyk/HexMod/blob/neoforge-26.3/port/README.md#build-from-source) with this port and its producer checkouts. Pass its Maven directory to the documented wrapper command.
