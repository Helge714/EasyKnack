# Build identity (developer reference)

## Version baseline

The first EasyKnack release is frozen as `0.1.0` on 2026-11-12. It covers the
accumulated features and intentional pre-release compatibility changes recorded
in the release notes. GLSwing remains independently versioned at `0.2.0-SNAPSHOT`;
the package pins and includes its exact reviewed runtime and corresponding sources.
After freezing this release, ordinary development continues at `0.1.1-SNAPSHOT`.
The release is manually built with an explicitly local identity; official release
CI remains future work. Publication status is recorded in the release report.

Assess subsequent changes against the selected release scope: compatible fixes
require patch releases, compatible features minor releases, and breaking changes
minor releases during 0.x development. Changes already covered by the current
planned version do not trigger another increment per edit or build. Release tags,
publication and removal of SNAPSHOT remain deliberate release steps.

`mvn package` (also `install` / `deploy`) generates
`META-INF/easyknack/build.properties` during `prepare-package`. GLSwing independently
generates `META-INF/glswing/build.properties`. Source versions remain in Maven.
Incremental IDE compilation and `mvn compile` do not allocate package identities.

Maven Java output is isolated from Eclipse automatically; see
[build isolation](BUILD-ISOLATION.md). Package paths remain under `target`, and
`-Deasyknack.buildDirectory=target/validation` still selects an entirely separate
Maven build tree when needed. Do not run `clean` alongside Eclipse compilation.
Generated node sources remain under `target/generated-sources/annotations` for
the IDE; after adding/removing nodes, refresh and let Eclipse compile them.

Properties include the Maven version/artifact, UTC build time, full Git commit,
dirty status (including untracked, non-ignored files), build kind and identifier.
Git absence, inaccessible repositories and source archives produce `unknown`
Git fields, never an assumed clean state.

Local IDs combine a UTC timestamp and random suffix; they are not sequential CI
numbers. GitHub Actions IDs include the workflow run number, run attempt and run
ID. This identifies a CI run, not proof of an approved release. Other CI systems
currently use a local-style ID. Published release versions/tags remain deliberate.

`BuildInfo.application()` and `BuildInfo.core()` expose packaged identities to
diagnostics. Class-directory launches read the product version from their owning checkout's
Maven POM and show `<version> — IDE / unpackaged`. This lookup is anchored to the
loaded class directory, including isolated validation output; it never uses the
process working directory or old package metadata. A missing version is reported
as `unknown`. IDE launches do not allocate build IDs. Missing metadata in an
older dependency is reported as unavailable. The audio diagnostics CSV includes
both identities. Help → About EasyKnack shows both identities in a selectable text
view. Installer versions use the numeric Maven product version; CI release identity
and publication remain separate work.

The generator requires a JDK with Java source-file launching (17 or newer here).
It only writes into the build output. Each package invocation creates a fresh
identity, so the complete JAR is intentionally not byte-for-byte reproducible.
