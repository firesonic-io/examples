package radiology.dicom

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper

import io.firesonic.script.api.ScriptSupport
import io.firesonic.script.api.http.*

/**
 * Minimal DICOMweb QIDO-RS client used by the radiology workflow.
 * Retries only transient transport failures, HTTP 429, and HTTP 5xx responses.
 */
final class DicomWebClient {

	private static final List<Long> RETRY_DELAYS = List.of(500L, 1500L)

	private static final TypeReference<List<Map<String, Object>>> LIST_OF_MAPS =
	new TypeReference<List<Map<String, Object>>>() {}

	private static final ObjectMapper MAPPER = new ObjectMapper()

	private final ScriptHttpClient client
	private final ScriptSupport support

	/** Creates a DICOMweb client backed by the FireSonic script HTTP API. */
	DicomWebClient(ScriptHttpClient client, ScriptSupport support) {
		this.client = Objects.requireNonNull(client, 'client')
		this.support = Objects.requireNonNull(support, 'support')
	}

	/** Finds DICOM studies by accession number. */
	List<Map<String, Object>> findStudiesByAccession(String accession) {
		if (accession == null || accession.isBlank()) {
			throw new IllegalArgumentException('accession must not be blank')
		}

		ScriptHttpResponse response = executeGetWithRetries(
				'/dicom-web/studies',
				[AccessionNumber: accession],
				'DICOMweb study search'
				)

		return parseArray(response.body)
	}

	/** Finds all DICOM series belonging to a study. */
	List<Map<String, Object>> findSeries(String studyInstanceUid) {
		if (!studyInstanceUid) {
			throw new IllegalArgumentException('studyInstanceUid must not be blank')
		}

		ScriptHttpResponse response = executeGetWithRetries(
				"/dicom-web/studies/${studyInstanceUid}/series",
				[:],
				'DICOMweb series search'
				)

		return parseArray(response.body)
	}

	/** Finds all DICOM instances belonging to a series. */
	List<Map<String, Object>> findInstances(
			String studyInstanceUid,
			String seriesInstanceUid) {

		if (!studyInstanceUid) {
			throw new IllegalArgumentException('studyInstanceUid must not be blank')
		}

		if (!seriesInstanceUid) {
			throw new IllegalArgumentException('seriesInstanceUid must not be blank')
		}

		ScriptHttpResponse response = executeGetWithRetries(
				"/dicom-web/studies/${studyInstanceUid}/series/${seriesInstanceUid}/instances",
				[:],
				'DICOMweb instance search'
				)

		return parseArray(response.body)
	}

	/** Executes a GET request with bounded retries for transient failures. */
	private ScriptHttpResponse executeGetWithRetries(
			String path,
			Map<String, ?> query,
			String operation) {

		return support.withRetries(operation, RETRY_DELAYS) {
			ScriptHttpResponse response = client.get(path, query)

			if (isRetryable(response.statusCode)) {
				throw new ScriptHttpException(
				"${operation} temporarily failed: HTTP ${response.statusCode}"
				)
			}

			if (!response.successful) {
				throw new NonRetryableHttpException(
				"${operation} failed: HTTP ${response.statusCode}"
				)
			}

			return response
		}
	}

	/** Returns true for HTTP status codes that are safe to retry. */
	private static boolean isRetryable(int statusCode) {
		return statusCode == 429 || statusCode >= 500
	}

	/** Parses a DICOM JSON array into a list of datasets. */
	private static List<Map<String, Object>> parseArray(String json) {
		try {
			return MAPPER.readValue(json, LIST_OF_MAPS)
		} catch (Exception ex) {
			throw new ScriptHttpException(
			'Failed to parse DICOMweb JSON response',
			ex
			)
		}
	}

	/** Marks permanent HTTP failures so the retry helper does not retry them. */
	private static final class NonRetryableHttpException extends RuntimeException {
		private static final long serialVersionUID = 1L

		NonRetryableHttpException(String message) {
			super(message)
		}
	}
}
