package radiology.dicom

/** Utility methods for reading values from DICOM JSON datasets. */
final class DicomJson {

	private DicomJson() {
	}

	/** Returns the first DICOM JSON Value element as a string, or null when absent. */
	static String firstString(Map<String, Object> dataset, String tag) {
		if (dataset == null || !tag) {
			return null
		}

		def element = dataset[tag]
		if (!(element instanceof Map)) {
			return null
		}

		def values = element['Value']
		if (!(values instanceof List) || values.isEmpty()) {
			return null
		}

		def value = values[0]
		return value != null ? value.toString() : null
	}

	/** Returns the first DICOM JSON Value element as an integer, or null when absent. */
	static Integer firstInteger(Map<String, Object> dataset, String tag) {
		String value = firstString(dataset, tag)
		if (!value) {
			return null
		}

		try {
			return Integer.valueOf(value)
		} catch (NumberFormatException ex) {
			throw new IllegalArgumentException(
					"Invalid integer value for DICOM tag '${tag}': ${value}",
					ex
			)
		}
	}

	/** Returns all DICOM JSON Value elements as strings. */
	static List<String> strings(Map<String, Object> dataset, String tag) {
		if (dataset == null || !tag) {
			return []
		}

		def element = dataset[tag]
		if (!(element instanceof Map)) {
			return []
		}

		def values = element['Value']
		if (!(values instanceof List) || values.isEmpty()) {
			return []
		}

		return values
				.findAll { it != null }
				.collect { it.toString() }
	}
}
