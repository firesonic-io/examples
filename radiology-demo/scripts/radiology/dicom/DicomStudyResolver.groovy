package radiology.dicom

/**
 * Resolves a DICOM study from DICOMweb and validates its identity before it is linked to FHIR.
 */
final class DicomStudyResolver {

	private final DicomWebClient dicomWeb

	/** Creates a resolver using the supplied DICOMweb client. */
	DicomStudyResolver(DicomWebClient dicomWeb) {
		this.dicomWeb = Objects.requireNonNull(dicomWeb, 'dicomWeb')
	}

	/**
	 * Resolves one study by accession and verifies the DICOM PatientID against HL7 PID-3.
	 */
	DicomStudy resolve(String accession, String expectedPatientId) {
		if (!accession) {
			throw new IllegalArgumentException('accession must not be blank')
		}

		if (!expectedPatientId) {
			throw new IllegalArgumentException('expectedPatientId must not be blank')
		}

		List<Map<String, Object>> studies =
				dicomWeb.findStudiesByAccession(accession)

		if (studies.size() != 1) {
			throw new IllegalStateException(
					"Expected exactly one DICOM study for accession '${accession}', found ${studies.size()}"
			)
		}

		Map<String, Object> study = studies[0]

		String studyUid = DicomJson.firstString(study, '0020000D')
		String patientId = DicomJson.firstString(study, '00100020')
		String dicomAccession = DicomJson.firstString(study, '00080050')
		String studyDate = DicomJson.firstString(study, '00080020')
		String studyTime = DicomJson.firstString(study, '00080030')
		String timezoneOffset = DicomJson.firstString(study, '00080201')
		List<String> modalities = DicomJson.strings(study, '00080061')

		if (!studyUid) {
			throw new IllegalStateException(
					"DICOM study for accession '${accession}' has no StudyInstanceUID"
			)
		}

		if (dicomAccession && dicomAccession != accession) {
			throw new IllegalStateException(
					"DICOM accession mismatch: expected '${accession}', found '${dicomAccession}'"
			)
		}

		if (patientId != expectedPatientId) {
			throw new IllegalStateException(
					"DICOM patient mismatch for accession '${accession}'"
			)
		}

		List<Map<String, Object>> rawSeries = dicomWeb.findSeries(studyUid)

		if (rawSeries.isEmpty()) {
			throw new IllegalStateException(
					"DICOM study '${studyUid}' contains no series"
			)
		}

		List<DicomSeries> series = rawSeries.collect { Map<String, Object> item ->
			return resolveSeries(studyUid, item)
		}

		return new DicomStudy(
				dicomAccession ?: accession,
				patientId,
				studyUid,
				studyDate,
				studyTime,
				timezoneOffset,
				modalities,
				series
		)
	}

	/** Resolves one series and its instances. */
	private DicomSeries resolveSeries(
			String studyUid,
			Map<String, Object> item) {

		String seriesUid = DicomJson.firstString(item, '0020000E')
		if (!seriesUid) {
			throw new IllegalStateException(
					"DICOM series in study '${studyUid}' has no SeriesInstanceUID"
			)
		}

		List<Map<String, Object>> rawInstances =
				dicomWeb.findInstances(studyUid, seriesUid)

		List<DicomInstance> instances = rawInstances.collect { Map<String, Object> instance ->
			return resolveInstance(seriesUid, instance)
		}

		return new DicomSeries(
				seriesUid,
				DicomJson.firstString(item, '00080060'),
				DicomJson.firstInteger(item, '00200011'),
				DicomJson.firstString(item, '0008103E'),
				instances
		)
	}

	/** Converts one DICOM JSON instance dataset to immutable instance metadata. */
	private static DicomInstance resolveInstance(
			String seriesUid,
			Map<String, Object> instance) {

		String sopInstanceUid = DicomJson.firstString(instance, '00080018')
		if (!sopInstanceUid) {
			throw new IllegalStateException(
					"DICOM instance in series '${seriesUid}' has no SOPInstanceUID"
			)
		}

		return new DicomInstance(
				DicomJson.firstString(instance, '00080016'),
				sopInstanceUid,
				DicomJson.firstInteger(instance, '00200013')
		)
	}
}
