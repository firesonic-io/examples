package radiology.fhir

import org.hl7.fhir.r4.model.ImagingStudy
import radiology.dicom.DicomInstance
import radiology.dicom.DicomSeries
import radiology.dicom.DicomStudy
import spock.lang.Specification

/** Sample unit test for converting resolved DICOM metadata to ImagingStudy. */
class ImagingStudyBuilderSpec extends Specification {

	def "build creates ImagingStudy with series and instances"() {
		given:
		DicomStudy study = new DicomStudy(
				'RAD-2026-008152',
				'PAT-DE-0004711',
				'1.2.826.0.1.3680043.8.498.100',
				'20261125',
				'094500',
				'+0100',
				['DX'],
				[
					new DicomSeries(
							'1.2.826.0.1.3680043.8.498.200',
							'DX',
							1,
							'Thorax PA und seitlich',
							[
								new DicomInstance(
										'1.2.840.10008.5.1.4.1.1.1.1',
										'1.2.826.0.1.3680043.8.498.301',
										1
										),
								new DicomInstance(
										'1.2.840.10008.5.1.4.1.1.1.1',
										'1.2.826.0.1.3680043.8.498.302',
										2
										)
							]
							)
				]
				)

		when:
		ImagingStudy imagingStudy = new ImagingStudyBuilder().build(
				study,
				'urn:uuid:patient',
				'urn:uuid:endpoint',
				'urn:uuid:service-request'
				)

		then:
		imagingStudy.status == ImagingStudy.ImagingStudyStatus.AVAILABLE
		imagingStudy.subject.reference == 'urn:uuid:patient'
		imagingStudy.basedOn[0].reference == 'urn:uuid:service-request'
		imagingStudy.endpoint[0].reference == 'urn:uuid:endpoint'
		imagingStudy.numberOfSeries == 1
		imagingStudy.numberOfInstances == 2
		imagingStudy.series[0].uid == '1.2.826.0.1.3680043.8.498.200'
		imagingStudy.series[0].instance.size() == 2
		imagingStudy.identifier.any {
			it.system == ImagingStudyBuilder.DICOM_UID_SYSTEM &&
			it.value == 'urn:oid:1.2.826.0.1.3680043.8.498.100'
		}
	}
}
