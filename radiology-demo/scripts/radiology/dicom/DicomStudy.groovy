package radiology.dicom

/** Immutable DICOM study metadata resolved from DICOMweb. */
final class DicomStudy {

	final String accession
	final String patientId
	final String studyInstanceUid
	final String studyDate
	final String studyTime
	final String timezoneOffset
	final List<String> modalities
	final List<DicomSeries> series

	/** Creates immutable study metadata. */
	DicomStudy(
			String accession,
			String patientId,
			String studyInstanceUid,
			String studyDate,
			String studyTime,
			String timezoneOffset,
			List<String> modalities,
			List<DicomSeries> series) {

		this.accession = accession
		this.patientId = patientId
		this.studyInstanceUid = studyInstanceUid
		this.studyDate = studyDate
		this.studyTime = studyTime
		this.timezoneOffset = timezoneOffset
		this.modalities = List.copyOf(modalities ?: [])
		this.series = List.copyOf(series ?: [])
	}
}
