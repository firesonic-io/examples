package radiology.fhir

import static radiology.ValidationHelper.*

import org.hl7.fhir.r4.model.*

import core.HL7Helper
import radiology.dicom.*


/** Builds FHIR ImagingStudy resources from validated DICOM metadata. */
final class ImagingStudyBuilder {

	static final String DICOM_UID_SYSTEM = 'urn:dicom:uid'

	private static final String DICOM_CODE_SYSTEM = 'http://dicom.nema.org/resources/ontology/DCM'

	private static final String ACCESSION_IDENTIFIER_SYSTEM = 'https://firesonic.io/fhir/identifier/radiology-accession'

	/** Builds an ImagingStudy and links it to Patient, Endpoint, and ServiceRequest references. */
	ImagingStudy build(
			DicomStudy study,
			String patientReference,
			String endpointReference,
			String serviceRequestReference) {

		Objects.requireNonNull(study, 'study')
		requireText(patientReference, 'patientReference')
		requireText(endpointReference, 'endpointReference')
		requireText(serviceRequestReference, 'serviceRequestReference')

		ImagingStudy imagingStudy = new ImagingStudy()
		imagingStudy.status = ImagingStudy.ImagingStudyStatus.AVAILABLE
		imagingStudy.subject = new Reference(patientReference)

		imagingStudy.identifier.add(
				new Identifier()
				.setSystem(DICOM_UID_SYSTEM)
				.setValue("urn:oid:${study.studyInstanceUid}")
				)

		imagingStudy.identifier.add(
				new Identifier()
				.setSystem(ACCESSION_IDENTIFIER_SYSTEM)
				.setValue(study.accession)
				)

		imagingStudy.endpoint.add(new Reference(endpointReference))
		imagingStudy.basedOn.add(new Reference(serviceRequestReference))

		DateTimeType started = resolveStarted(study)
		if (started != null) {
			imagingStudy.setStartedElement(started)
		}

		imagingStudy.numberOfSeries = study.series.size()
		imagingStudy.numberOfInstances = countInstances(study)

		study.modalities.each { String modality ->
			imagingStudy.modality.add(dicomCoding(modality))
		}

		study.series.each { DicomSeries dicomSeries ->
			addSeries(imagingStudy, dicomSeries)
		}

		return imagingStudy
	}

	/** Adds one resolved DICOM series and all of its instances. */
	private static void addSeries(
			ImagingStudy imagingStudy,
			DicomSeries dicomSeries) {

		ImagingStudy.ImagingStudySeriesComponent series = imagingStudy.addSeries()
		series.uid = dicomSeries.seriesInstanceUid

		if (dicomSeries.seriesNumber != null) {
			series.number = dicomSeries.seriesNumber
		}
		if (dicomSeries.modality) {
			series.modality = dicomCoding(dicomSeries.modality)
		}
		if (dicomSeries.description) {
			series.description = dicomSeries.description
		}

		series.numberOfInstances = dicomSeries.instances.size()

		dicomSeries.instances.each { DicomInstance dicomInstance ->
			addInstance(series, dicomInstance)
		}
	}

	/** Adds one DICOM instance to an ImagingStudy series. */
	private static void addInstance(
			ImagingStudy.ImagingStudySeriesComponent series,
			DicomInstance dicomInstance) {

		ImagingStudy.ImagingStudySeriesInstanceComponent instance =
				series.addInstance()

		instance.uid = dicomInstance.sopInstanceUid

		if (dicomInstance.sopClassUid) {
			instance.sopClass =
					new Coding()
					.setSystem(DICOM_UID_SYSTEM)
					.setCode(dicomInstance.sopClassUid)
		}

		if (dicomInstance.instanceNumber != null) {
			instance.number = dicomInstance.instanceNumber
		}
	}

	/** Resolves DICOM StudyDate, StudyTime, and timezone as FHIR dateTime. */
	private static DateTimeType resolveStarted(DicomStudy study) {
		if (!study.studyDate || !study.studyTime || !study.timezoneOffset) {
			return null
		}

		return HL7Helper.readTS(
				study.studyDate + study.studyTime + study.timezoneOffset
				)
	}

	/** Counts all instances across the study series. */
	private static int countInstances(DicomStudy study) {
		return study.series.sum { it.instances.size() } ?: 0
	}

	/** Creates a DICOM ontology coding. */
	private static Coding dicomCoding(String code) {
		return new Coding()
				.setSystem(DICOM_CODE_SYSTEM)
				.setCode(code)
	}
}
