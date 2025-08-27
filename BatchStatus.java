package openAI;

// This enum contains codes for OpenAI batch completion status.

public enum BatchStatus {
	COMPLETED,
	IN_PROGRESS,
	FAILED_TOKEN_LIMIT,		// exceeded token limit
	FAILED_QUOTA,			// insufficient quota
	FAILED_CONTEXT_LENGTH,	// exceeded context length
	FAILED_EXPIRED,			// could not be completed in 24-hour window
	FAILED_CANCELED,		// the batch was manually canceled
	FAILED_UNKNOWN,			// unknown reason
	UNKNOWN
}
