# libs/

Every jar this build compiles against. They are `compileOnly` in `build.gradle`
(see the comment there for why Spigot stubs only) and are supplied as files, not
resolved from a Maven repository: `repositories {}` is deliberately empty so a
missing jar fails the build instead of silently linking a different artifact.

## Checksums

`dependencies.lock` is the source of truth: one line per jar with its SHA-256 and
where it comes from.

```text
<file>\t<sha256>\t<source>
```

- `source` is an `https://` URL when the exact artifact is publicly downloadable
  (Maven Central today, 12 of 16 jars).
- `source` is `manual:<coordinates>` when the artifact is a SpigotMC/Codemc
  build that has no reliable public URL. Those four (spigot-api,
  bungeecord-chat, examination-api, item-nbt-api-plugin) must be supplied by
  hand; the lock still pins their checksums.

```bash
./gradlew verifyLibs          # check every jar against the lock (offline)
./gradlew fetchLibs           # (re)download the entries that have a URL
```

`verifyLibs` fails on a missing jar or a checksum mismatch. `fetchLibs` downloads
to a temp file, verifies the checksum, and only then replaces the jar; it needs
network and is never wired into `check`.

## Changing a dependency

1. Add the jar and its line in `dependencies.lock` (same commit).
2. Add it to the `compileOnly files(...)` list in `build.gradle`.
3. Run `./gradlew check --offline` to prove the build still works offline.

Never edit a checksum on its own: change the jar with it, and say in the commit
where the new jar came from.
