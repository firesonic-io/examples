# Orthanc DICOM samples

Orthanc installation and deployment are **outside the scope** of this example. Install Orthanc from its [official documentation](https://orthanc.uclouvain.be/book/) and enable the [official DICOMweb plugin](https://orthanc.uclouvain.be/book/plugins/dicomweb.html).

For the workstation demonstration, configure:

- Orthanc REST API: `http://localhost:8042`
- DICOMweb base: `http://localhost:8042/dicom-web`
- HTTP Basic credentials: configure your local credentials; the Groovy sample expects username `orthanc` and reads the password from `ORTHANC_PASSWORD` in `scripts/script.properties`.

Use a service address accessible *from the FireSonic runtime*; `localhost` means the runtime's own host.

## Upload the supplied DICOM images

Run from this `orthanc/` directory, substituting your own **local** Orthanc password:

```bash
curl -u orthanc:YOUR_LOCAL_PASSWORD -X POST -H 'Content-Type: application/dicom' --data-binary @dicom/chest-pa.dcm http://localhost:8042/instances
curl -u orthanc:YOUR_LOCAL_PASSWORD -X POST -H 'Content-Type: application/dicom' --data-binary @dicom/chest-ll.dcm http://localhost:8042/instances
```

Check the study by its accession number:

```bash
curl -u orthanc:YOUR_LOCAL_PASSWORD -H 'Accept: application/dicom+json' 'http://localhost:8042/dicom-web/studies?AccessionNumber=RAD-2026-008152'
```

On Windows PowerShell use `curl.exe` if the `curl` alias behaves differently.

The two DICOM files and `dicom/study-manifest.json` are from the recorded synthetic demo. `generate_dicom.py` uses the **included original CC0 JPEG files** in `orthanc/images/`. To regenerate the sample objects, install `numpy`, `Pillow`, and `pydicom` in a separate Python environment, move/delete the existing DICOM outputs first, and run `python generate_dicom.py` from `orthanc/`. The script creates new UIDs and a new manifest; do not mix newly generated objects with the recorded study without updating references.

**Image sources / licenses:** Both radiographs are by Mikael Häggström, from Wikimedia Commons, dedicated under CC0 1.0. The original file-page URLs, license links, and JPEG checksums are documented in [`../LICENSES/THIRD_PARTY_IMAGES.md`](../LICENSES/THIRD_PARTY_IMAGES.md).

**Security:** local HTTP/Basic auth settings are for development only. Do not expose them publicly or use real patient data.

## Original JPEGs

- [`images/chest-pa.jpg`](images/chest-pa.jpg) — normal PA chest radiograph, CC0 1.0.
- [`images/chest-lateral.jpg`](images/chest-lateral.jpg) — normal lateral chest radiograph, CC0 1.0.

See [image notices](../LICENSES/THIRD_PARTY_IMAGES.md) for the original Wikimedia Commons sources and license texts.
