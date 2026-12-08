package radiology.workflow

import core.HL7Helper
import core.HL7SegmentScanner
import groovy.util.logging.Slf4j
import io.firesonic.fhir.FhirClient
import io.firesonic.script.api.MessageEnvelope
import io.firesonic.script.api.ScriptSupport
import io.firesonic.script.api.http.ScriptHttpClient
import org.hl7.fhir.r4.model.Bundle
import org.hl7.fhir.r4.model.Coding
import org.hl7.fhir.r4.model.Endpoint
import org.hl7.fhir.r4.model.ImagingStudy
import radiology.dicom.DicomStudy
import radiology.dicom.DicomStudyResolver
import radiology.dicom.DicomWebClient
import radiology.fhir.EndpointBuilder
import radiology.fhir.ImagingStudyBuilder
import radiology.fhir.RadiologyBundleEnricher
import radiology.fhir.TerminologyService

/**
 * Coordinates post-conversion radiology enrichment: DICOM study resolution,
 * terminology translation, and FHIR ImagingStudy/Endpoint linking.
 */
@Slf4j(value = "LOG")
final class RadiologyWorkflow {

	private static final String LOCAL_SOURCE_SYSTEM = '99RIS'
	private static final String LOCAL_CANONICAL_SYSTEM =
			'https://firesonic.io/fhir/CodeSystem/99RIS'
	private static final String LOINC_SYSTEM = 'http://loinc.org'
	private static final String ENDPOINT_IDENTIFIER_SYSTEM =
			'https://firesonic.io/fhir/identifier/dicomweb-endpoint'
	private static final String ENDPOINT_IDENTIFIER_VALUE = 'orthanc-dicomweb'
	private static final String ENDPOINT_NAME = 'Orthanc DICOMweb'
	private static final String RADIOLOGY_DIAGNOSTIC_SERVICE = 'RAD'

	private final DicomStudyResolver dicomStudyResolver
	private final EndpointBuilder endpointBuilder
	private final ImagingStudyBuilder imagingStudyBuilder
	private final TerminologyService terminologyService

	private RadiologyWorkflow(
			DicomStudyResolver dicomStudyResolver,
			EndpointBuilder endpointBuilder,
			ImagingStudyBuilder imagingStudyBuilder,
			TerminologyService terminologyService) {

		this.dicomStudyResolver = Objects.requireNonNull(
				dicomStudyResolver,
				'dicomStudyResolver'
		)
		this.endpointBuilder = Objects.requireNonNull(
				endpointBuilder,
				'endpointBuilder'
		)
		this.imagingStudyBuilder = Objects.requireNonNull(
				imagingStudyBuilder,
				'imagingStudyBuilder'
		)
		this.terminologyService = Objects.requireNonNull(
				terminologyService,
				'terminologyService'
		)
	}

	/** Builds the workflow and its internal radiology collaborators from SDK services/configuration. */
	static RadiologyWorkflow create(
			ScriptHttpClient dicomWebClient,
			Map<String, Object> dicomWebHttpProps,
			ScriptSupport support,
			FhirClient fhir) {

		Objects.requireNonNull(dicomWebClient, 'dicomWebClient')
		Objects.requireNonNull(dicomWebHttpProps, 'dicomWebHttpProps')
		Objects.requireNonNull(support, 'support')
		Objects.requireNonNull(fhir, 'fhir')

		String dicomWebBaseUrl = normalizeBaseUrl(
				dicomWebHttpProps.get('baseUrl') as String
		)

		DicomWebClient dicomWeb = new DicomWebClient(dicomWebClient, support)
		DicomStudyResolver dicomStudyResolver = new DicomStudyResolver(dicomWeb)
		EndpointBuilder endpointBuilder = new EndpointBuilder(
				ENDPOINT_IDENTIFIER_SYSTEM,
				ENDPOINT_IDENTIFIER_VALUE,
				ENDPOINT_NAME,
				"${dicomWebBaseUrl}/dicom-web"
		)

		return new RadiologyWorkflow(
				dicomStudyResolver,
				endpointBuilder,
				new ImagingStudyBuilder(),
				new TerminologyService(fhir)
		)
	}

	/** Enriches supported radiology ORU^R01 Bundles and leaves other messages unchanged. */
	Bundle process(MessageEnvelope envelope, Bundle bundle) {
		if (!bundle || !bundle.entry || !isOruR01(envelope)) {
			return bundle
		}

		def obr = HL7SegmentScanner
				.byName(envelope.hl7Message, 'OBR')
				.find()

		if (obr == null || !isRadiologyObr(obr.segment())) {
			return bundle
		}

		String accession = HL7Helper.safeGet(obr.segment(), 18)
		if (!accession) {
			return bundle
		}

		String hl7PatientId = resolvePatientMrn(envelope)
		if (!hl7PatientId) {
			throw new IllegalStateException('HL7 patient MRN is missing')
		}

		DicomStudy study = resolveDicomStudy(accession, hl7PatientId)
		logDicomStudy(study)
		enrichTerminology(bundle)
		enrichImagingStudy(bundle, study)

		return bundle
	}

	/** Resolves and validates the DICOM study, logging a concise workflow failure on error. */
	private DicomStudy resolveDicomStudy(String accession, String hl7PatientId) {
		try {
			return dicomStudyResolver.resolve(accession, hl7PatientId)
		} catch (Exception e) {
			LOG.error(
					"Radiology enrichment failed for accession={}: {}",
					accession,
					e.message
			)
			throw e
		}
	}

	/** Translates the exam code to LOINC and normalizes local radiology coding systems. */
	private void enrichTerminology(Bundle bundle) {
		Coding localExam = RadiologyBundleEnricher.findExamCoding(
				bundle,
				LOCAL_SOURCE_SYSTEM,
				LOCAL_CANONICAL_SYSTEM
		)

		Coding loinc = terminologyService.translate(
				LOCAL_CANONICAL_SYSTEM,
				localExam.code,
				LOINC_SYSTEM
		)

		RadiologyBundleEnricher.enrichExamCoding(
				bundle,
				LOCAL_CANONICAL_SYSTEM,
				localExam.code,
				loinc
		)

		RadiologyBundleEnricher.normalizeLocalObservationCodingSystem(
				bundle,
				LOCAL_SOURCE_SYSTEM,
				LOCAL_CANONICAL_SYSTEM
		)

		LOG.info(
				"Terminology mapping verified: {}|{} -> {}|{} ({})",
				LOCAL_CANONICAL_SYSTEM,
				localExam.code,
				loinc.system,
				loinc.code,
				loinc.display
		)
	}

	/** Builds and links Endpoint and ImagingStudy resources into the transaction Bundle. */
	private void enrichImagingStudy(Bundle bundle, DicomStudy study) {
		String patientReference =
				RadiologyBundleEnricher.findPatientReference(bundle)
		String serviceRequestReference =
				RadiologyBundleEnricher.findServiceRequestReference(bundle)

		Endpoint endpoint = endpointBuilder.build()
		String endpointReference = RadiologyBundleEnricher.addEndpoint(
				bundle,
				endpoint,
				ENDPOINT_IDENTIFIER_SYSTEM,
				ENDPOINT_IDENTIFIER_VALUE
		)

		ImagingStudy imagingStudy = imagingStudyBuilder.build(
				study,
				patientReference,
				endpointReference,
				serviceRequestReference
		)

		String imagingStudyReference = RadiologyBundleEnricher.addImagingStudy(
				bundle,
				imagingStudy,
				study.studyInstanceUid
		)

		RadiologyBundleEnricher.addImagingStudyToMessageHeaderFocus(
				bundle,
				imagingStudyReference
		)

		RadiologyBundleEnricher.linkDiagnosticReportToImagingStudy(
				bundle,
				imagingStudyReference
		)

		LOG.info(
				"Radiology FHIR enrichment: endpointRef={}, imagingStudyRef={}, bundleEntries={}",
				endpointReference,
				imagingStudyReference,
				bundle.entry.size()
		)
	}

	/** Returns true for the ORU^R01 message type handled by this workflow. */
	private static boolean isOruR01(MessageEnvelope envelope) {
		return envelope.messageCode == 'ORU' && envelope.triggerEvent == 'R01'
	}

	/** Returns true when OBR-24 identifies the report as radiology. */
	private static boolean isRadiologyObr(Object obrSegment) {
		return HL7Helper.safeGet(obrSegment, 24) == RADIOLOGY_DIAGNOSTIC_SERVICE
	}

	/** Resolves the first PID-3.1 patient identifier used for DICOM identity verification. */
	private static String resolvePatientMrn(MessageEnvelope envelope) {
		def pid = HL7SegmentScanner
				.byName(envelope.hl7Message, 'PID')
				.find()

		if (pid == null) {
			return null
		}

		return HL7Helper.safeGet(pid.segment(), 3, 1)
	}

	/** Logs the validated study summary without patient demographics or credentials. */
	private static void logDicomStudy(DicomStudy study) {
		int instanceCount = study.series.sum { it.instances.size() } ?: 0

		LOG.info(
				"DICOM study verified: accession={}, patientId={}, studyUid={}, date={}, time={}, timezone={}, modalities={}, series={}, instances={}",
				study.accession,
				study.patientId,
				study.studyInstanceUid,
				study.studyDate,
				study.studyTime,
				study.timezoneOffset,
				study.modalities,
				study.series.size(),
				instanceCount
		)
	}

	/** Validates and normalizes the configured DICOMweb base URL. */
	private static String normalizeBaseUrl(String baseUrl) {
		if (!baseUrl || baseUrl.isBlank()) {
			throw new IllegalStateException('dicomwebHttp.baseUrl is required')
		}

		return baseUrl.replaceAll('/+$', '')
	}
}
