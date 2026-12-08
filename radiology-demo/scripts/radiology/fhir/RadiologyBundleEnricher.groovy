package radiology.fhir

import org.hl7.fhir.r4.model.*


/** Utility methods for enriching and linking radiology resources inside a FHIR transaction Bundle. */
final class RadiologyBundleEnricher {

	private RadiologyBundleEnricher() {
	}

	/** Adds a shared Endpoint when not already present and returns its Bundle reference. */
	static String addEndpoint(
			Bundle bundle,
			Endpoint endpoint,
			String identifierSystem,
			String identifierValue) {

		Bundle.BundleEntryComponent existing = bundle.entry.find { Bundle.BundleEntryComponent entry ->
			if (!(entry.getResource() instanceof Endpoint)) {
				return false
			}

			Endpoint existingEndpoint = (Endpoint) entry.getResource()
			return existingEndpoint.identifier.any {
				it.system == identifierSystem && it.value == identifierValue
			}
		}

		if (existing != null) {
			return existing.fullUrl
		}

		String fullUrl = "urn:uuid:${UUID.randomUUID()}"

		bundle.addEntry()
				.setFullUrl(fullUrl)
				.setResource(endpoint)
				.getRequest()
				.setMethod(Bundle.HTTPVerb.PUT)
				.setUrl("Endpoint?identifier=${encodeIdentifierToken(identifierSystem, identifierValue)}")

		return fullUrl
	}

	/** Returns the usable Bundle reference for the first Patient. */
	static String findPatientReference(Bundle bundle) {

		Bundle.BundleEntryComponent entry = bundle.entry.find {
			it.getResource() instanceof Patient
		}

		if (entry == null) {
			throw new IllegalStateException('FHIR Bundle contains no Patient')
		}

		if (entry.fullUrl) {
			return entry.fullUrl
		}

		Patient patient = (Patient) entry.getResource()
		if (patient.idElement?.hasIdPart()) {
			return "Patient/${patient.idElement.idPart}"
		}

		throw new IllegalStateException(
		'Patient Bundle entry has no usable reference'
		)
	}

	/** Returns the usable Bundle reference for the first ServiceRequest. */
	static String findServiceRequestReference(Bundle bundle) {

		Bundle.BundleEntryComponent entry = bundle.entry.find {
			it.getResource() instanceof ServiceRequest
		}

		if (entry == null) {
			throw new IllegalStateException('FHIR Bundle contains no ServiceRequest')
		}

		if (entry.fullUrl) {
			return entry.fullUrl
		}

		ServiceRequest serviceRequest = (ServiceRequest) entry.getResource()
		if (serviceRequest.idElement?.hasIdPart()) {
			return "ServiceRequest/${serviceRequest.idElement.idPart}"
		}

		throw new IllegalStateException(
		'ServiceRequest Bundle entry has no usable reference'
		)
	}

	/** Adds an ImagingStudy when the DICOM Study UID is not already present and returns its reference. */
	static String addImagingStudy(
			Bundle bundle,
			ImagingStudy imagingStudy,
			String studyInstanceUid) {

		String identifierValue = "urn:oid:${studyInstanceUid}"
		String dicomUidSystem = ImagingStudyBuilder.DICOM_UID_SYSTEM

		Bundle.BundleEntryComponent existing = bundle.entry.find { Bundle.BundleEntryComponent entry ->
			if (!(entry.getResource() instanceof ImagingStudy)) {
				return false
			}

			ImagingStudy existingStudy = (ImagingStudy) entry.getResource()
			return existingStudy.identifier.any {
				it.system == dicomUidSystem && it.value == identifierValue
			}
		}

		if (existing != null) {
			return existing.fullUrl
		}

		String fullUrl = "urn:uuid:${UUID.randomUUID()}"

		bundle.addEntry()
				.setFullUrl(fullUrl)
				.setResource(imagingStudy)
				.getRequest()
				.setMethod(Bundle.HTTPVerb.PUT)
				.setUrl("ImagingStudy?identifier=${encodeIdentifierToken(dicomUidSystem, identifierValue)}")

		return fullUrl
	}

	/** Adds the ImagingStudy Bundle reference to MessageHeader.focus once. */
	static void addImagingStudyToMessageHeaderFocus(
			Bundle bundle,
			String imagingStudyReference) {

		if (!imagingStudyReference) {
			return
		}

		Bundle.BundleEntryComponent entry = bundle.entry.find {
			it.getResource() instanceof MessageHeader
		}

		if (entry == null) {
			return
		}

		MessageHeader header = (MessageHeader) entry.getResource()
		boolean alreadyPresent = header.focus.any {
			it.reference == imagingStudyReference
		}

		if (!alreadyPresent) {
			header.addFocus(new Reference(imagingStudyReference))
		}
	}

	/** Links the DiagnosticReport to the supplied ImagingStudy reference once. */
	static void linkDiagnosticReportToImagingStudy(
			Bundle bundle,
			String imagingStudyReference) {

		Bundle.BundleEntryComponent entry = bundle.entry.find {
			it.getResource() instanceof DiagnosticReport
		}

		if (entry == null) {
			throw new IllegalStateException('FHIR Bundle contains no DiagnosticReport')
		}

		DiagnosticReport report = (DiagnosticReport) entry.getResource()
		boolean alreadyLinked = report.imagingStudy.any {
			it.reference == imagingStudyReference
		}

		if (!alreadyLinked) {
			report.addImagingStudy(new Reference(imagingStudyReference))
		}
	}

	/** Normalizes local exam coding and adds the translated coding to order/report resources. */
	static void enrichExamCoding(
			Bundle bundle,
			String localSystem,
			String localCode,
			Coding translatedCoding) {

		bundle.entry.each { Bundle.BundleEntryComponent entry ->
			Resource resource = entry.getResource()

			if (resource instanceof ServiceRequest) {
				enrichCode(resource.code, localSystem, localCode, translatedCoding)
			} else if (resource instanceof DiagnosticReport) {
				enrichCode(resource.code, localSystem, localCode, translatedCoding)
			}
		}
	}

	/** Replaces the local Observation code-system alias with its canonical URI. */
	static void normalizeLocalObservationCodingSystem(
			Bundle bundle,
			String sourceSystem,
			String canonicalSystem) {

		bundle.entry.each { Bundle.BundleEntryComponent entry ->
			Resource resource = entry.getResource()

			if (resource instanceof Observation) {
				Observation observation = (Observation) resource
				observation.code?.coding?.each { Coding coding ->
					if (coding.system == sourceSystem) {
						coding.system = canonicalSystem
					}
				}
			}
		}
	}

	/** Finds the local radiology exam coding on the ServiceRequest. */
	static Coding findExamCoding(
			Bundle bundle,
			String sourceSystem,
			String canonicalSystem) {

		Bundle.BundleEntryComponent entry = bundle.entry.find {
			it.getResource() instanceof ServiceRequest
		}

		if (entry == null) {
			throw new IllegalStateException('FHIR Bundle contains no ServiceRequest')
		}

		ServiceRequest serviceRequest = (ServiceRequest) entry.getResource()
		Coding coding = serviceRequest.code?.coding?.find {
			it.system == sourceSystem || it.system == canonicalSystem
		}

		if (coding == null || !coding.code) {
			throw new IllegalStateException(
			'ServiceRequest contains no local radiology exam coding'
			)
		}

		return coding.copy()
	}

	/** Encodes the FHIR token separator for conditional identifier searches. */
	private static String encodeIdentifierToken(
			String system,
			String value) {

		String encodedSystem = system.replace('|', '%7C')
		String encodedValue = value.replace('|', '%7C')

		return "${encodedSystem}%7C${encodedValue}"
	}

	/** Updates the local system and adds a translated coding when it is not already present. */
	private static void enrichCode(
			CodeableConcept concept,
			String localSystem,
			String localCode,
			Coding translatedCoding) {

		if (concept == null) {
			return
		}

		Coding local = concept.coding.find { it.code == localCode }
		if (local != null) {
			local.system = localSystem
		}

		boolean alreadyPresent = concept.coding.any {
			it.system == translatedCoding.system && it.code == translatedCoding.code
		}

		if (!alreadyPresent) {
			concept.addCoding(translatedCoding.copy())
		}
	}
}
