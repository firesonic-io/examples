package radiology.fhir

import org.hl7.fhir.r4.model.Endpoint
import spock.lang.Specification

/** Sample unit test for FHIR Endpoint creation. */
class EndpointBuilderSpec extends Specification {

	def "build creates active DICOMweb endpoint"() {
		given:
		EndpointBuilder builder = new EndpointBuilder(
				'https://firesonic.io/fhir/identifier/dicomweb-endpoint',
				'orthanc-dicomweb',
				'Orthanc DICOMweb',
				'http://localhost:8042/dicom-web'
				)

		when:
		Endpoint endpoint = builder.build()

		then:
		endpoint.status == Endpoint.EndpointStatus.ACTIVE
		endpoint.identifier[0].system ==
				'https://firesonic.io/fhir/identifier/dicomweb-endpoint'
		endpoint.identifier[0].value == 'orthanc-dicomweb'
		endpoint.connectionType.system == EndpointBuilder.CONNECTION_TYPE_SYSTEM
		endpoint.connectionType.code == EndpointBuilder.CONNECTION_TYPE_CODE
		endpoint.address == 'http://localhost:8042/dicom-web'
	}
}
