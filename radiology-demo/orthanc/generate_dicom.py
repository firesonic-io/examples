from pathlib import Path
from datetime import datetime, timezone, timedelta
import json

import numpy as np
from PIL import Image

from pydicom.dataset import FileDataset, FileMetaDataset
from pydicom.uid import (
    ExplicitVRLittleEndian,
    PYDICOM_IMPLEMENTATION_UID,
    generate_uid,
)

ROOT = Path(__file__).resolve().parent
IMAGES = ROOT / "images"
OUTPUT = ROOT / "dicom"
OUTPUT.mkdir(exist_ok=True)

STUDY_DATE = "20261125"
STUDY_TIME = "094500"
TIMEZONE_OFFSET = "+0100"

# DICOM Digital X-Ray Image Storage - For Presentation
DX_SOP_CLASS = "1.2.840.10008.5.1.4.1.1.1.1"

# Generate one Study UID and one Series UID.
study_uid = generate_uid()
series_uid = generate_uid()

def create_instance(filename, view, instance_number):
    source = IMAGES / filename
    destination = OUTPUT / f"chest-{view.lower()}.dcm"

    if not source.is_file():
        raise FileNotFoundError(source)

    # Convert JPEG to uncompressed 8-bit grayscale.
    with Image.open(source) as image:
        pixels = np.asarray(image.convert("L"), dtype=np.uint8)

    rows, columns = pixels.shape
    sop_uid = generate_uid()

    meta = FileMetaDataset()
    meta.MediaStorageSOPClassUID = DX_SOP_CLASS
    meta.MediaStorageSOPInstanceUID = sop_uid
    meta.TransferSyntaxUID = ExplicitVRLittleEndian
    meta.ImplementationClassUID = PYDICOM_IMPLEMENTATION_UID

    ds = FileDataset(
        str(destination),
        {},
        file_meta=meta,
        preamble=b"\0" * 128
    )

    # Character encoding
    ds.SpecificCharacterSet = "ISO_IR 192"

    # Patient
    ds.PatientName = "Mustermann^Max"
    ds.PatientID = "PAT-DE-0004711"
    ds.PatientBirthDate = "19820315"
    ds.PatientSex = "M"

    # Study
    ds.StudyInstanceUID = study_uid
    ds.StudyDate = STUDY_DATE
    ds.StudyTime = STUDY_TIME
    ds.AccessionNumber = "RAD-2026-008152"
    ds.StudyID = "RAD2026008152"
    ds.StudyDescription = "Röntgen-Thorax in zwei Ebenen"
    ds.ReferringPhysicianName = "Schneider^Anna"
    ds.StudyStatusID = "COMPLETED"

    # Institution
    ds.InstitutionName = "Klinikum Musterstadt"

    # Series
    ds.SeriesInstanceUID = series_uid
    ds.SeriesNumber = 1
    ds.Modality = "DX"
    ds.SeriesDescription = "Thorax PA und seitlich"
    ds.SeriesDate = STUDY_DATE
    ds.SeriesTime = STUDY_TIME
    ds.PresentationIntentType = "FOR PRESENTATION"

    # Instance
    ds.SOPClassUID = DX_SOP_CLASS
    ds.SOPInstanceUID = sop_uid
    ds.InstanceNumber = instance_number
    ds.ImageType = ["DERIVED", "SECONDARY"]
    ds.ContentDate = STUDY_DATE
    ds.ContentTime = STUDY_TIME
    ds.AcquisitionDate = STUDY_DATE
    ds.AcquisitionTime = STUDY_TIME
    ds.TimezoneOffsetFromUTC = TIMEZONE_OFFSET

    # Image identification
    ds.BodyPartExamined = "CHEST"
    ds.ViewPosition = view
    ds.PatientOrientation = ["L", "F"]
    ds.BurnedInAnnotation = "NO"
    ds.LossyImageCompression = "01"
    ds.DerivationDescription = (
        "Demo image converted from a public JPEG. "
        "Not an original clinical DICOM acquisition."
    )
    ds.ConversionType = "WSD"

    # DX image presentation
    ds.PixelIntensityRelationship = "LIN"
    ds.PixelIntensityRelationshipSign = 1
    ds.PresentationLUTShape = "IDENTITY"
    ds.WindowCenter = 127
    ds.WindowWidth = 255
    ds.RescaleIntercept = "0"
    ds.RescaleSlope = "1"
    ds.RescaleType = "US"

    # Pixel data
    ds.Rows = rows
    ds.Columns = columns
    ds.SamplesPerPixel = 1
    ds.PhotometricInterpretation = "MONOCHROME2"
    ds.BitsAllocated = 8
    ds.BitsStored = 8
    ds.HighBit = 7
    ds.PixelRepresentation = 0
    ds.PixelData = pixels.tobytes()

    ds.save_as(destination, enforce_file_format=True)

    print(f"Created: {destination.name}")
    print(f"  View: {view}")
    print(f"  Resolution: {columns}x{rows}")
    print(f"  SOP Instance UID: {sop_uid}")

    return {
        "file": destination.name,
        "view": view,
        "sopInstanceUID": sop_uid
    }


# Do not silently replace a previously generated study.
if list(OUTPUT.glob("*.dcm")):
    raise RuntimeError(
        "DICOM output already exists. "
        "Move or remove old files before regenerating."
    )

instances = [
    create_instance("chest-pa.jpg", "PA", 1),
    create_instance("chest-lateral.jpg", "LL", 2),
]

manifest = {
    "patientId": "PAT-DE-0004711",
    "accessionNumber": "RAD-2026-008152",
    "studyInstanceUID": study_uid,
    "seriesInstanceUID": series_uid,
    "instances": instances
}

(OUTPUT / "study-manifest.json").write_text(
    json.dumps(manifest, indent=2),
    encoding="utf-8"
)

print("\nStudy generation complete.")
print(f"Study Instance UID: {study_uid}")
print(f"Series Instance UID: {series_uid}")
