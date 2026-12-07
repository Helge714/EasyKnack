# Maven and Eclipse output isolation

Ordinary Maven builds use `target/maven-classes` and `target/maven-test-classes`.
Eclipse m2e automatically activates `eclipse-output` through its `m2e.version`
property ([Eclipse documentation](https://wiki.eclipse.org/M2E-WTP_FAQ)) and retains `target/classes` and `target/test-classes`. The same policy
is defined in the GLSwing parent and EasyKnack POMs. JARs, native tools and
runtime libraries retain their existing locations under `target`.

Run normal `mvn package` / `mvn install`; do not enable `eclipse-output` for
packaging. Maven Update Project reads the IDE profile automatically; manual
`.classpath` edits are unnecessary. The icon refresh helper explicitly selects
the IDE profile for its resource-copy step only. Generated node sources remain
under `target/generated-sources/annotations`, which Eclipse compiles itself.

The shared **EasyKnack Build Nodes** launch uses `.local/maven-eclipse` so it
can run alongside a terminal build using `target`. Both build launches disable
`eclipse-output` explicitly. **EasyKnack Build Nodes and Audio** still publishes
the development audio host under `target/native`. For another independent Java
build from the terminal, use
`mvn "-P!eclipse-output" "-Deasyknack.buildDirectory=.local/maven-check" verify`.

This separates Java compiler output and incremental compiler status. It does
not make simultaneous Maven builds in one checkout safe, nor permit Maven
`clean` while Eclipse is building: clean removes the whole target directory.
Use a separate checkout/build directory for fully concurrent clean builds.

## Artifact gate

`maven-jar-plugin` recreates the JAR on every package build. After packaging,
`scripts/VerifyJar.java` checks a primary class for every Java source, compares
all compiler output files byte-for-byte with the archive, and requires important
generated resources/metadata. Failure stops the lifecycle before install/deploy.
This also runs with tests skipped. Do not bypass it with direct `jar:jar` or
`install:install` goal invocations. GLSwing carries its own independent copy;
EasyKnack still depends only on the external Maven artifact.

Regression fixtures reject metadata-only archives, modified class bytes, missing
resources and missing generated entries, and accept a complete artifact.
The original incomplete Core JAR was observed; a shared Eclipse/Maven output
collision was possible, but its precise historical cause was not established.
The isolation removes that collision and the gate rejects the observed defect.
