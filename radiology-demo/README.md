# FireSonic Radiology Demo — HL7 v2 to FHIR R4 with DICOMweb

A reproducible example based on the **FireSonic Beyond HL7-to-FHIR Conversion** radiology demo. FireSonic Developer SDK Groovy hooks enrich an HL7 v2.5.1 `ORU^R01` radiology report with Orthanc DICOMweb metadata, RIS-to-LOINC terminology translation, and FHIR R4 `ImagingStudy` and `Endpoint` resources.

## Requirements

- FireSonic Developer SDK, installed separately (SDK license and dependencies are not distributed here)
- Java/IntelliJ IDEA as required by the SDK distribution
- Orthanc installed independently with its DICOMweb plugin enabled; HAPI FHIR R4 JPA installed independently with transaction and ConceptMap `$translate` support
- cURL — required to upload DICOM files to Orthanc and import FHIR terminology resources. On Windows PowerShell, use curl.exe instead of curl

## Contents

| Path | Contents |
| --- | --- |
| `input/` | Actual synthetic HL7 v2.5.1 ORU^R01 radiology report |
| `scripts/` | Working Groovy hooks and radiology workflow classes |
| `rules/` | Patient and Encounter semantic rules from the source SDK project |
| `config/sdk.properties.example` | Example SDK runner configuration |
| `orthanc/` | Two DICOM examples, original CC0 JPEGs, study manifest, generation script and upload instructions |
| `terminology/` | Supplied local CodeSystem and ConceptMap |
| `output/sample-transaction-bundle.json` | Example 11-entry FHIR transaction request |
| `LICENSES/THIRD_PARTY_IMAGES.md` | Image sources, author, CC0 license links, and checksums |

## Quick start

### 1. Install or connect Orthanc and upload imaging data

Install Orthanc using the [official Orthanc documentation](https://orthanc.uclouvain.be/book/) and enable its [DICOMweb plugin](https://orthanc.uclouvain.be/book/plugins/dicomweb.html). Installation, containers, and server provisioning are outside this demo's scope.

Configure Orthanc to be reachable from FireSonic at these **local demo endpoints**:

| Service | Demo URL |
| --- | --- |
| Orthanc REST API | `http://localhost:8042` |
| DICOMweb QIDO-RS/WADO-RS | `http://localhost:8042/dicom-web` |

The sample SDK script uses HTTP Basic authentication with username `orthanc`. Configure your local credentials and set `ORTHANC_PASSWORD` in `scripts/script.properties` accordingly. If FireSonic runs in a container or on another host, `localhost` must be replaced by a reachable address.

From `orthanc/`, upload the supplied DICOM files to your running Orthanc:

```bash
curl -u orthanc:YOUR_LOCAL_PASSWORD -X POST -H 'Content-Type: application/dicom' --data-binary @dicom/chest-pa.dcm http://localhost:8042/instances
curl -u orthanc:YOUR_LOCAL_PASSWORD -X POST -H 'Content-Type: application/dicom' --data-binary @dicom/chest-ll.dcm http://localhost:8042/instances
```

Check study lookup:

```bash
curl -u orthanc:YOUR_LOCAL_PASSWORD -H 'Accept: application/dicom+json' 'http://localhost:8042/dicom-web/studies?AccessionNumber=RAD-2026-008152'
```

See [orthanc/README.md](orthanc/README.md) for verification details. On Windows PowerShell use `curl.exe` instead of `curl` where necessary.

### 2. Install or connect HAPI FHIR R4

Install a HAPI FHIR JPA server using the [official HAPI FHIR JPA documentation](https://hapifhir.io/hapi-fhir/docs/server_jpa/) or [JPA Server Starter](https://github.com/hapifhir/hapi-fhir-jpaserver-starter). Server installation and distribution are outside the scope of this repository.

For the recorded demonstration the FHIR R4 base URL was `http://localhost:8085/fhir`. Configure your server or adjust FireSonic SDK's `fhir.server.base.url` accordingly. Check:

```bash
curl -H 'Accept: application/fhir+json' http://localhost:8085/fhir/metadata
```

The server must support FHIR transactions and the terminology operation `ConceptMap/$translate`.

### 3. Upload terminology resources

From `terminology/`:

```bash
curl -X PUT -H 'Content-Type: application/fhir+json' --data-binary @codesystem-99ris.json http://localhost:8085/fhir/CodeSystem/fs-demo-99ris
curl -X PUT -H 'Content-Type: application/fhir+json' --data-binary @conceptmap-99ris-loinc.json http://localhost:8085/fhir/ConceptMap/fs-demo-99ris-loinc
```

Expected `XR-CHEST-2V` → `http://loinc.org|36643-5`. See [terminology/README.md](terminology/README.md) for an example `$translate` request.

### 4. Install scripts and configure SDK

1. Download and configure the FireSonic Developer SDK separately.
2. Back up its existing `scripts/` and `rules/` directories.
3. Copy the contents of this example's `scripts/` and `rules/` into the SDK project's matching directories, reviewing overwrites (notably `Main.groovy` and `script.properties`).
4. Start from `config/sdk.properties.example` to configure **your SDK's existing** `config/sdk.properties` (do not replace your SDK license configuration blindly). Use `sdk.output.mode=fhirserver` when you want HAPI persistence; `folder` is useful for JSON inspection.
5. In SDK `scripts/script.properties`, set `ORTHANC_PASSWORD` to your local Orthanc password. Its `dicomwebHttp` points to `http://localhost:8042` and uses HTTP Basic auth. Use a secret store for real deployments; `localhost` works only when the SDK can reach that host (e.g., when run directly from the workstation, not necessarily inside Docker).
6. Copy the sample input HL7 file into the SDK's configured `sdk.input.dir`.

### 5. Run the SDK

Execute the SDK runner as described by your installed SDK distribution (for example from IntelliJ). The integration's `Main.groovy` handles only radiology `ORU^R01` messages in `postConvert()`. It resolves the DICOM study, validates patient identity, translates the examination code via the FHIR client, and adds `Endpoint` and `ImagingStudy` to the transaction.

### 6. Verify the results

After running the SDK with `input/oru-r01-dicomweb-demo.hl7`:

1. Check the SDK logs for DICOM study resolution, patient validation, and translation of `XR-CHEST-2V` to LOINC `36643-5`.
2. In HAPI FHIR, inspect the persisted `ImagingStudy`, `Endpoint`, `DiagnosticReport`, and `MessageHeader` resources.
3. Confirm that `ImagingStudy.subject` references the demo Patient, `ImagingStudy.basedOn` references `ServiceRequest`, and `ImagingStudy.endpoint` references the Orthanc Endpoint.
4. Confirm that `DiagnosticReport.imagingStudy` references the ImagingStudy and that `MessageHeader.focus` includes it.
5. Inspect [`output/sample-transaction-bundle.json`](output/sample-transaction-bundle.json). It contains 11 transaction entries:

   | FHIR resource | Entries |
   | --- | ---: |
   | MessageHeader | 1 |
   | Patient | 1 |
   | Encounter | 1 |
   | ServiceRequest | 1 |
   | DiagnosticReport | 1 |
   | Observation | 4 |
   | Endpoint | 1 |
   | ImagingStudy | 1 |
   | **Total** | **11** |

**Note:** The included Bundle is a transaction **request**, not a server response. Verify persisted resources in your own HAPI FHIR instance after running the example.

## Expected sample identifiers

| Item | Value |
| --- | --- |
| Patient ID | `PAT-DE-0004711` |
| Accession number (`OBR-18`) | `RAD-2026-008152` |
| Modality | `DX` |
| DICOM Study Instance UID | `1.2.826.0.1.3680043.8.498.31643393760901230161611776331754462957` |
| DICOM content | 1 series, 2 SOP instances |
| Local RIS code | `XR-CHEST-2V` (`99RIS`) |
| LOINC | `36643-5` |

## Scope and limitations

This is a synthetic **local developer demonstration**, not a clinical deployment recipe. Real systems require appropriate authentication/TLS, patient identifier governance, PACS access controls, and a deliberate failure/retry strategy. The sample uses local demo passwords and hardcoded example code systems. Original DICOM pixels remain in Orthanc; FHIR stores study metadata and references.

**Licensing:** The source radiographs are CC0 1.0. See [image sources and licensing](LICENSES/THIRD_PARTY_IMAGES.md). Other files follow the licensing terms of the parent `examples` repository.
