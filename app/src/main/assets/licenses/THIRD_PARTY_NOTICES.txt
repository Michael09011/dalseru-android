# Third-party notices — DALSERU 0.1.0-alpha

This review covers this build's resolved Android debug runtime graph, not Gradle
plugins, testing libraries, other ABI variants, or all output of the native toolchain.
The inventory identifies resolved platforms/constraints as distinct from installed
AAR/JAR artifacts. It is not a legal clearance for public redistribution.

- LiteRT-LM Android 0.16.1 — Google, [upstream source and license](https://github.com/google-ai-edge/LiteRT-LM/tree/v0.16.1).
  The shipped ARM64 JNI library comes from the matching Maven AAR. Its own Apache 2.0
  license and the AAR's **complete 2,053,178-byte native third-party notice** are
  reproduced verbatim in this source project and APK. The presence of a license
  in that broad upstream notice does not establish that corresponding code was
  linked. The full closure of statically linked native sources is not independently reconstructed.
- javax.annotation-api 1.3.2 — the shipped library's license file and distribution
  metadata describe CDDL 1.0 / GPL v2 with Classpath Exception. The exact Maven
  sources JAR is mirrored unmodified under the APK's licenses/sources folder
  and in the project. Its [published source artifact](https://repo.maven.apache.org/maven2/javax/annotation/javax.annotation-api/1.3.2/javax.annotation-api-1.3.2-sources.jar)
  has SHA-256 `128971e52e0d84a66e3b6e049dab8ad7b2c58b7e1ad37fa2debd3d40c2947b95`.
  This notice does not relicense the app or the other components.
- Google ADK Kotlin 2.0.0 — [Apache-2.0](https://github.com/google/adk-kotlin/blob/v2.0.0/LICENSE).
- AndroidX, Jetpack Compose, Room, WorkManager, Kotlin and Kotlin coroutines — see
  the exact component rows and embedded notices. Names and versions with absent or
  ambiguous upstream metadata are marked for review, not assumed to be Apache.
- Models are **not distributed** in the APK or source ZIP. Gemma 3 1B is obtained
  under its gated Gemma terms; the pinned Gemma 4 E2B release is Apache-2.0.
  See docs/MODELS.md for the precise model paths and limits.

Human-readable inventory and machine-readable CycloneDX SBOM accompany the private
test output. In-app access: Settings → Open source licenses. The app does not
fetch documentation or notices from the network.

## Other non-Apache declarations
- AndroidX AppSearch external protobuf 1.1.0: BSD-3-Clause, included provider notice in APK metadata.
- Google API Common 2.64.0 and Google Auth Library credentials/oauth2-http
  1.48.0: upstream POMs declare BSD (three-clause/New). Source:
  [API Common](https://github.com/googleapis/sdk-platform-java/tree/main/api-common-java),
  [Google Auth](https://github.com/googleapis/google-auth-library-java).
  Exact per-version notice reconciliation for these JARs remains an item for public release.
- kXML2 2.3.0: BSD-style/Public Domain declarations from the POM; upstream source
  archive's license text is copied verbatim.
- Reactive Streams for JVM 1.0.4: upstream MIT-0 text copied verbatim.
- SLF4J API 2.0.16: MIT, included provider notice in APK metadata.
