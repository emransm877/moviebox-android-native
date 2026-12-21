# In-app legal notices

**Me → About MovieBox** exposes the current version/build, offline privacy, MIT project license, third-party notices, full Apache 2.0 license and resolved release library versions. Website/source/support links require a tap; viewing offline notices makes no network requests.

The project MIT license applies only to original source/documentation. It grants no rights to external catalogue artwork, media or upstream branding.

After dependency or privacy/license changes, run `:app:lintRelease`, `python tools/sync_legal_assets.py` and `python tools/sync_legal_assets.py --check`. This local utility reads the resolved release package model and cached Maven POMs (including inherited parent licenses), bundles exact coordinates, retains archive notices when present and excludes build/test dependencies. New license families require explicit full-license handling; they cannot silently inherit Apache coverage. It installs no automatic hook and does not publish or download code.

The bundled Apache text was retrieved from https://www.apache.org/licenses/LICENSE-2.0.txt; SHA-256 `cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30`.

Firebase Messaging and its resolved dependencies are included in 0.1.5 for opt-in push alerts. Regenerate this inventory after any dependency change. Google SDK terms are also bundled from https://developer.android.com/studio/terms.html. This screen does not claim a legal compliance certification.

The resolved configured release currently contains 80 library coordinates. The Datastore external Protobuf license is bundled from https://raw.githubusercontent.com/protocolbuffers/protobuf/v3.25.5/LICENSE (SHA-256 `6e5e117324afd944dcf67f36cf329843bc1a92229a8cd9bb573d7a83130fea7d`). Exact Kotlin POM metadata under docs/legal-metadata is fetched from Maven Central artifact coordinate URLs; it is only a local fallback when Gradle does not retain the POM.
