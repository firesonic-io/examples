# Third-party chest radiograph image notices

These notices apply to the **underlying JPEG pixel images** stored at `orthanc/images/` and to the corresponding **DICOM demo files** in `orthanc/dicom/` that embed those images with synthetic DICOM metadata.

The image author **Mikael Häggström** dedicated both original works to the public domain under **Creative Commons CC0 1.0 Universal**. Attribution is not required under CC0, but is provided here for provenance and transparency.

**License:** https://creativecommons.org/publicdomain/zero/1.0/

**Official license legal code:** https://creativecommons.org/publicdomain/zero/1.0/legalcode

## 1. Posteroanterior (PA) chest X-ray

- Included JPEG: `orthanc/images/chest-pa.jpg`
- Derived DICOM: `orthanc/dicom/chest-pa.dcm`
- Original title: **Normal posteroanterior (PA) chest radiograph (X-ray).jpg**
- Original author: **Mikael Häggström**
- Source file page: https://commons.wikimedia.org/wiki/File:Normal_posteroanterior_(PA)_chest_radiograph_(X-ray).jpg
- Original image download: use the **Original file** link on the Wikimedia Commons source page (avoids a guessed upload path).
- License: **CC0 1.0 Universal** (see license links above and the licensing section of the file page)
- Source JPEG: 1,929 × 2,207 pixels
- SHA-1 (included JPEG): `3124c4cf4c55eb3d2defa9b909f08f94e941ec43`
- Verification: The included JPEG's SHA-1 and dimensions match the checksum and dimensions reported by Wikimedia Commons for the published file.

## 2. Lateral chest X-ray

- Included JPEG: `orthanc/images/chest-lateral.jpg`
- Derived DICOM: `orthanc/dicom/chest-ll.dcm`
- Original title: **Normal lateral chest radiograph (X-ray).jpg**
- Original author: **Mikael Häggström**
- Source file page: https://commons.wikimedia.org/wiki/File:Normal_lateral_chest_radiograph_(X-ray).jpg
- Original image download: https://upload.wikimedia.org/wikipedia/commons/8/8f/Normal_lateral_chest_radiograph_%28X-ray%29.jpg
- License: **CC0 1.0 Universal** (see license links above and the licensing section of the file page)
- Source JPEG: 1,769 × 2,453 pixels
- SHA-1 (included JPEG): `6a2ac62e9e0965ac0cc21110018ecf3c6fcd1ad5`
- Verification: The included JPEG has the same dimensions and appearance as the Wikimedia Commons original. Its byte-for-byte identity was not independently compared against a fresh download in this build.

## How the DICOM files were made

The demo uses `orthanc/generate_dicom.py` to convert each JPEG to uncompressed grayscale pixel data and embed it in a DICOM object. Study, series, patient, accession and instance metadata were created for this **synthetic integration demo**, not taken from the original radiographic studies. The supplied `.dcm` files are from the recorded run; regenerating creates new UIDs. No claim is made that the synthetic DICOM objects satisfy full clinical DX IOD conformance.

### Important distinction

The **source images are CC0**. This notice does **not** license the independently authored FireSonic Groovy scripts or other repository contents. Those follow the license policy of the parent `firesonic-io/examples` repository. The CC0 dedication also does not imply clinical suitability or endorsement by the image author.
