# Clean build — 6 December 2026

Current source and artifacts replace the previous infected server archive. Download `artifacts/SellGUI-3.1.8-pixelprofiler.1.jar` or the `clean-build-2026-12-06` release. SHA-256: `19d619adf5fb14174e8207f4edc03295585761c8d8fba0abdce1f46d7efd9edf`.

Build from the repository root using JDK 21: `mvn package`. Then run `python verify_artifact.py target/SellGUI-3.1.8-pixelprofiler.1.jar`. The verifier checks ZIP CRC, known LMX entry names and class references, including embedded JARs. It does not certify every malware family.

All 14 existing/added SellGUI tests passed, including exact processed-goods pricing and invalid-price fallback.

The editable PixelProfilerHook now checks BMSProcessedGoods.unitPrice first, preserving processed-food sales. Missing, disabled or nonpositive/nonfinite processed prices fall back to the normal PixelProfiler quote. Existing sale reporting/restocking remains unchanged. Supply the compile-only API JARs specified in pom.xml under libs/ locally; they are not release artifacts.

Old commits are retained as history and may contain superseded infected archives. Do not use binaries from historical commits. Current branch artifacts and current release downloads were replaced and checksum verified.
