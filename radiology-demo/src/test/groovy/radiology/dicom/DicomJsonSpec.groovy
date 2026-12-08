package radiology.dicom

import spock.lang.Specification

/** Sample unit tests for DICOM JSON helpers. */
class DicomJsonSpec extends Specification {

	def "firstString returns first DICOM JSON value"() {
		given:
		Map<String, Object> dataset = [
			'00100020': [
				vr : 'LO',
				Value: ['PAT-DE-0004711']
			]
		]

		expect:
		DicomJson.firstString(dataset, '00100020') == 'PAT-DE-0004711'
	}
}
