package radiology.dicom

/** Immutable DICOM instance metadata used to build FHIR ImagingStudy instances. */
record DicomInstance(
		String sopClassUid,
		String sopInstanceUid,
		Integer instanceNumber) {
}
