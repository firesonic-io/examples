package radiology.fhir

import org.hl7.fhir.r4.model.Bundle
import org.hl7.fhir.r4.model.Identifier
import org.hl7.fhir.r4.model.ImagingStudy
import spock.lang.Specification

/**
 * Sample unit test for radiology Bundle enrichment
 * and conditional ImagingStudy identity.
 */
class RadiologyBundleEnricherSpec extends Specification {

	def "addImagingStudy creates conditional PUT with encoded token separator"() {

		given:
		Bundle bundle = new Bundle()
		bundle.type = Bundle.BundleType.TRANSACTION

		String studyUid =
				'1.2.826.0.1.3680043.8.498.100'

		ImagingStudy imagingStudy =
				new ImagingStudy()

		imagingStudy.status =
				ImagingStudy.ImagingStudyStatus.AVAILABLE

		imagingStudy.identifier.add(
				new Identifier()
				.setSystem(
						ImagingStudyBuilder.DICOM_UID_SYSTEM
						)
				.setValue(
						"urn:oid:${studyUid}"
						)
				)

		when:
		String fullUrl =
				RadiologyBundleEnricher.addImagingStudy(
				bundle,
				imagingStudy,
				studyUid
				)

		then:
		fullUrl.startsWith('urn:uuid:')

		bundle.entry.size() == 1

		bundle.entry[0].getResource() instanceof ImagingStudy

		and:
		ImagingStudy stored =
				(ImagingStudy) bundle.entry[0].getResource()

		stored.identifier.any {
			it.system == ImagingStudyBuilder.DICOM_UID_SYSTEM &&
			it.value == "urn:oid:${studyUid}"
		}

		and:
		bundle.entry[0].request.method ==
				Bundle.HTTPVerb.PUT

		bundle.entry[0].request.url ==
				"ImagingStudy?identifier=urn:dicom:uid%7Curn:oid:${studyUid}"
	}
}