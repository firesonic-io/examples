import io.firesonic.script.api.DeliveryResult
import io.firesonic.script.api.IntegrationScript
import io.firesonic.script.api.MessageEnvelope

import org.hl7.fhir.r4.model.Bundle

import groovy.util.logging.Slf4j
import io.firesonic.fhir.FhirClient
import io.firesonic.script.api.*
import io.firesonic.script.api.http.ScriptHttpClient
import io.firesonic.script.api.http.ScriptHttpClientFactory
import radiology.workflow.RadiologyWorkflow

/**
 * FireSonic entry point for the radiology DICOMweb demo integration.
 * Owns SDK wiring and delegates message enrichment to {@link RadiologyWorkflow}.
 */
@Slf4j(value = "LOG")
class Main implements IntegrationScript {

	@ScriptProperty("scriptVersion")
	String scriptVersion = "unknown"

	@ScriptProperty("dicomwebHttp")
	Map<String, Object> dicomWebHttpProps

	@InjectFhir
	FhirClient fhir

	@InjectSupport
	ScriptSupport support

	@InjectHttp
	ScriptHttpClientFactory httpClientFactory

	private RadiologyWorkflow radiologyWorkflow

	/** Initializes the DICOMweb HTTP client and radiology workflow. */
	@Override
	void onStartup() {
		ScriptHttpClient dicomWebClient = httpClientFactory.create(
				"dicomweb", dicomWebHttpProps)

		radiologyWorkflow = RadiologyWorkflow.create(
				dicomWebClient, dicomWebHttpProps, support, fhir)

		LOG.info("Radiology integration initialized")
	}

	/** Accepts all messages; workflow-level filtering happens after conversion. */
	@Override
	FilterResult shouldProcess(MessageEnvelope envelope) {
		return FilterResult.accept()
	}

	/** Leaves the inbound HL7 message unchanged before conversion. */
	@Override
	MessageEnvelope preConvert(MessageEnvelope envelope) {
		return envelope
	}

	/** Delegates post-conversion radiology enrichment to the workflow. */
	@Override
	Bundle postConvert(MessageEnvelope envelope, Bundle bundle) {
		if (!bundle || !bundle.entry ||
				envelope?.messageCode != 'ORU' || envelope?.triggerEvent != 'R01') {

			return bundle
		}

		return radiologyWorkflow.process(envelope, bundle)
	}

	/** Returns the configured script version. */
	@Override
	String scriptVersion() {
		return scriptVersion
	}
}
