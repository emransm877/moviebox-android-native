# Third-party notices

## Authored source

The service adapter, library storage, resource policies, native navigation icons
and playback foundations are adapted from the MIT-licensed independently
authored MovieBox Android TV project. Preserve the adjacent LICENSE with this
source. The phone implementation and local download helper are new authored
source. No protected upstream APK is a build input.

## Dependencies

AndroidX RecyclerView, Media3 and associated AndroidX dependencies are distributed
under the Apache License 2.0. Their notices and licence metadata remain in the
Gradle dependencies and packaged metadata. Refer to the resolved dependency
report for the exact build versions.

## Service content and branding

Catalogue responses, artwork, media and MovieBox branding are not licensed by
this project's source-code licence. No transfer of those rights is claimed.
Network protocol compatibility does not establish service ownership or a right
to redistribute third-party works. Publication of independently authored source does not grant distribution rights to those third-party materials.

## Documentation and test assets

See [test fixture provenance](docs/TEST_FIXTURES.md). Catalogue artwork visible in
application screenshots remains third-party material, not MIT-licensed project
art. Optional captured-art test bytes are excluded from this public source.
The bundled short playback fixture is generated test media. Gradle wrapper
components retain the Gradle project licensing; AndroidX dependencies retain
their Apache-2.0 license and resolved notices.

## Optional Firebase notifications

Firebase Messaging, Firebase Installations, Data Transport and associated libraries are included for opt-in notifications. Most declare Apache-2.0. Google Play services and selected Firebase interoperability components declare the Android Software Development Kit License. The in-app library inventory records the exact resolved release coordinates and declared licenses; full Apache-2.0 and Google SDK terms are bundled for offline reading. No Google Analytics SDK is added for this feature. These licenses do not transfer ownership of external catalogue content or branding.

AndroidX Datastore external Protobuf includes Protocol Buffers under BSD-3-Clause; the full upstream notice is bundled as PROTOBUF-BSD-3-CLAUSE.txt. Exact Kotlin Maven license metadata is retained under docs/legal-metadata from repo.maven.apache.org.
