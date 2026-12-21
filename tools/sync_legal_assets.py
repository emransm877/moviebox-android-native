"""Refresh/check offline legal assets from the resolved release model and cached Maven POMs.
Run after :app:lintRelease. Does not download code, start workflows or publish.
A new license family fails closed until its full license/notice handling is added.
"""
from pathlib import Path
import argparse
import hashlib
import json
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}
APACHE_SHA256 = "cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30"

def declared_licenses(cache, group, artifact, version, seen=None):
    seen = set() if seen is None else seen
    key = (group, artifact, version)
    if key in seen:
        raise ValueError("Cyclic Maven parent metadata")
    seen.add(key)
    pom = next((cache/group/artifact/version).glob("*/*.pom"), None)
    if pom is None:
        candidate=ROOT/"docs/legal-metadata"/("-".join(key)+".pom")
        if candidate.exists(): pom=candidate
    if pom is None:
        raise ValueError("Missing cached POM: " + ":".join(key))
    tree = ET.parse(pom).getroot()
    namespace = NS if tree.tag.startswith("{") else {}
    prefix = "m:" if namespace else ""
    values = [{"name": item.findtext(prefix+"name", namespaces=namespace), "url": item.findtext(prefix+"url", namespaces=namespace)} for item in tree.findall(prefix+"licenses/"+prefix+"license", namespace)]
    if not values:
        parent = tree.find(prefix+"parent", namespace)
        if parent is not None:
            values = declared_licenses(cache, *(parent.findtext(prefix+part, namespaces=namespace) for part in ("groupId", "artifactId", "version")), seen)
    if not values:
        raise ValueError("No declared license for " + ":".join(key))
    return values

def expected_files(model, cache):
    package = ET.parse(model).getroot().find("package")
    if package is None:
        raise ValueError("Resolved release package model is missing")
    coordinates = sorted({item.get("name", "").split("@")[0] for item in package.iter("dependency")})
    if not coordinates:
        raise ValueError("Resolved release package has no dependencies")
    records, notices = [], []
    for coordinate in coordinates:
        group, artifact, version = coordinate.split(":")
        licenses = declared_licenses(cache, group, artifact, version)
        if any("apache" not in (item["name"] or "").lower() and item["name"] not in ("Android Software Development Kit License", "BSD-3-Clause") for item in licenses):
            raise ValueError("Add full-license handling before shipping: " + coordinate + " " + str(licenses))
        records.append({"coordinate": coordinate, "licenses": licenses})
        for archive in sorted((cache/group/artifact/version).glob("*/*")):
            if archive.suffix not in (".jar", ".aar"):
                continue
            with zipfile.ZipFile(archive) as source:
                for entry in sorted(source.namelist()):
                    upper = entry.upper()
                    if upper.startswith("META-INF/") and ("LICENSE" in upper or "NOTICE" in upper) and not entry.endswith("/"):
                        notices.append(coordinate + " / " + entry + "\n" + source.read(entry).decode("utf-8", "strict"))
    lines = ["Open-source libraries", "", "This app includes the following resolved release libraries. License declarations come from Maven metadata (including inherited parent metadata). Most libraries use Apache 2.0; Google Play services and selected interop libraries use the Android Software Development Kit License. The external Protobuf library uses BSD-3-Clause. All full texts are available in this app.", ""]
    lines += [record["coordinate"] + " - " + "; ".join(item["name"] for item in record["licenses"]) for record in records]
    lines += ["", "AndroidX: Android Open Source Project contributors. Kotlin and annotations: JetBrains contributors. Guava: Google and contributors. Their own copyright and license notices remain applicable.", "", "Dependency archive notices", "\n\n".join(notices) if notices else "No additional META-INF license or NOTICE text was present in these dependency archives. Refer to the full Apache License and upstream source notices."]
    files = {"DEPENDENCIES.txt": "\n".join(lines)+"\n", "DEPENDENCIES.json": json.dumps({"scope": "Resolved release package dependencies; build/test tools excluded", "licenses": ["Apache-2.0", "Android-SDK", "BSD-3-Clause"], "libraries": records}, indent=2)}
    for source, destination in (("LICENSE", "PROJECT-MIT.txt"), ("THIRD_PARTY_NOTICES.md", "THIRD-PARTY-NOTICES.txt"), ("docs/PRIVACY.md", "PRIVACY.txt")):
        files[destination] = (ROOT/source).read_text(encoding="utf-8")
    return files, len(records)

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--model", type=Path, default=ROOT/"app/build/intermediates/incremental/lintAnalyzeRelease/release-artifact-dependencies.xml")
    parser.add_argument("--cache", type=Path, default=Path.home()/".gradle/caches/modules-2/files-2.1")
    args = parser.parse_args()
    assets = ROOT/"app/src/main/assets/licenses"
    apache = (assets/"APACHE-2.0.txt").read_bytes()
    if hashlib.sha256(apache).hexdigest() != APACHE_SHA256:
        raise SystemExit("Full Apache 2.0 license text does not match its recorded upstream digest")
    sdk = (assets/"GOOGLE-ANDROID-SDK-LICENSE.txt").read_bytes()
    if hashlib.sha256(sdk).hexdigest() != "58b413e55f464c9d9c5d535d8383a2bbe67434f6274927347a1be3ce7abdc1f8":
        raise SystemExit("Google Android SDK license text does not match its recorded upstream digest")
    files, count = expected_files(args.model, args.cache)
    mismatches = []
    for name, text in files.items():
        destination = assets/name
        if args.check:
            if not destination.exists() or destination.read_bytes() != text.encode("utf-8"):
                mismatches.append(name)
        else:
            destination.write_bytes(text.encode("utf-8"))
    if mismatches:
        raise SystemExit("Stale/missing legal assets: " + ", ".join(mismatches))
    print(json.dumps({"status": "PASS", "mode": "check" if args.check else "refresh", "release_libraries": count}))

if __name__ == "__main__":
    main()
