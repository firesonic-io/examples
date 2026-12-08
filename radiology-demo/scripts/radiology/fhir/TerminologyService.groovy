package radiology.fhir

import static radiology.ValidationHelper.*

import org.hl7.fhir.r4.model.*

import io.firesonic.fhir.FhirClient


/** Performs terminology translation through the configured FHIR terminology service. */
final class TerminologyService {

	private final FhirClient fhir

	/** Creates the terminology service using the injected FireSonic FHIR client. */
	TerminologyService(FhirClient fhir) {
		this.fhir = Objects.requireNonNull(fhir, 'fhir')
	}

	/** Translates one source coding to exactly one coding in the requested target system. */
	Coding translate(
			String sourceSystem,
			String sourceCode,
			String targetSystem) {

		requireText(sourceSystem, 'sourceSystem')
		requireText(sourceCode, 'sourceCode')
		requireText(targetSystem, 'targetSystem')

		Parameters response =
				fhir.translate()
				.fromSystemAndCode(sourceSystem, sourceCode)
				.toCodeSystem(targetSystem)
				.andReturnParameters()

		Parameters.ParametersParameterComponent result =
				response.parameter.find { it.name == 'result' }

		boolean matched =
				result?.value instanceof BooleanType &&
				((BooleanType) result.value).booleanValue()

		if (!matched) {
			throw new IllegalStateException(
			"No terminology mapping found for ${sourceSystem}|${sourceCode}"
			)
		}

		List<Coding> matches =
				response.parameter
				.findAll { it.name == 'match' }
				.collect { Parameters.ParametersParameterComponent match ->
					def concept = match.part.find { it.name == 'concept' }
					return concept?.value instanceof Coding
							? (Coding) concept.value
							: null
				}
				.findAll { it != null && it.system == targetSystem }

		if (matches.size() != 1) {
			throw new IllegalStateException(
			"Expected exactly one ${targetSystem} mapping for ${sourceSystem}|${sourceCode}, found ${matches.size()}"
			)
		}

		return matches[0].copy()
	}
}
