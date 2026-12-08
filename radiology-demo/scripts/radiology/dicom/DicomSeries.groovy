package radiology.dicom

/** Immutable DICOM series metadata including its resolved instances. */
final class DicomSeries {

	final String seriesInstanceUid
	final String modality
	final Integer seriesNumber
	final String description
	final List<DicomInstance> instances

	/** Creates immutable series metadata. */
	DicomSeries(
			String seriesInstanceUid,
			String modality,
			Integer seriesNumber,
			String description,
			List<DicomInstance> instances) {

		this.seriesInstanceUid = seriesInstanceUid
		this.modality = modality
		this.seriesNumber = seriesNumber
		this.description = description
		this.instances = List.copyOf(instances ?: [])
	}
}
