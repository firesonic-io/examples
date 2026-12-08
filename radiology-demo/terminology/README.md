# FHIR R4 terminology setup

The supplied demo uses **two terminology resources only**:

- `codesystem-99ris.json` — local RIS CodeSystem
- `conceptmap-99ris-loinc.json` — mapping to LOINC

**No ValueSet is required or used in this workflow.**

Install a HAPI FHIR R4 JPA server separately using the [official JPA documentation](https://hapifhir.io/hapi-fhir/docs/server_jpa/). For the recorded demo, the server was available at `http://localhost:8085/fhir`; use another base URL if needed.

Import the resources (from this `terminology/` directory):

```bash
curl -X PUT -H 'Content-Type: application/fhir+json' --data-binary @codesystem-99ris.json http://localhost:8085/fhir/CodeSystem/fs-demo-99ris
curl -X PUT -H 'Content-Type: application/fhir+json' --data-binary @conceptmap-99ris-loinc.json http://localhost:8085/fhir/ConceptMap/fs-demo-99ris-loinc
```

Verify that the server's `ConceptMap/$translate` operation supports the local source system and target coding:

```bash
curl -G -H 'Accept: application/fhir+json' \
  --data-urlencode 'system=https://firesonic.io/fhir/CodeSystem/99RIS' \
  --data-urlencode 'code=XR-CHEST-2V' \
  --data-urlencode 'targetsystem=http://loinc.org' \
  'http://localhost:8085/fhir/ConceptMap/$translate'
```

The demonstrated mapping is `XR-CHEST-2V` → LOINC `36643-5` (XR Chest 2 Views). Your HAPI deployment must expose the relevant terminology functionality; installation and server provisioning are not supplied here.
