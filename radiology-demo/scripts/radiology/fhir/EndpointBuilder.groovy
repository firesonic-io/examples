package radiology.fhir

import static radiology.ValidationHelper.*

import org.hl7.fhir.r4.model.*


/** Builds the stable FHIR Endpoint representing the configured DICOMweb service. */
final class EndpointBuilder {

	static final String CONNECTION_TYPE_SYSTEM = 'http://terminology.hl7.org/CodeSystem/endpoint-connection-type'

	static final String CONNECTION_TYPE_CODE = 'dicom-wado-rs'

	private final String identifierSystem
	private final String identifierValue
	private final String name
	private final String address

	/** Creates an Endpoint builder with stable identity and address. */
	EndpointBuilder(
	String identifierSystem,
	String identifierValue,
	String name,
	String address) {

		this.identifierSystem = requireText(identifierSystem, 'identifierSystem')
		this.identifierValue = requireText(identifierValue, 'identifierValue')
		this.name = requireText(name, 'name')
		this.address = requireText(address, 'address')
	}

	/** Builds the DICOMweb Endpoint referenced by ImagingStudy. */
	Endpoint build() {
		Endpoint endpoint = new Endpoint()
		endpoint.status = Endpoint.EndpointStatus.ACTIVE
		endpoint.name = name
		endpoint.identifier = [
			new Identifier()
			.setSystem(identifierSystem)
			.setValue(identifierValue)
		]
		endpoint.connectionType =
				new Coding()
				.setSystem(CONNECTION_TYPE_SYSTEM)
				.setCode(CONNECTION_TYPE_CODE)
				.setDisplay('DICOM WADO-RS')
		endpoint.payloadType = [
			new CodeableConcept().setText('DICOM')
		]
		endpoint.address = address
		return endpoint
	}
}
