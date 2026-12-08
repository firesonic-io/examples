package radiology


/**
 * Common validation helpers for Groovy integration scripts.
 */
final class ValidationHelper {

	private ValidationHelper() {
	}

	/**
	 * Requires a non-blank text value.
	 */
	static String requireText(
			String value,
			String name) {

		if (!value || value.isBlank()) {
			throw new IllegalArgumentException(
			"${name} must not be blank"
			)
		}

		return value
	}
}