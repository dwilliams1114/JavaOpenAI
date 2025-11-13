package openAI;

// This structure holds information about the response of an OpenAI LLM.

public class OpenAIResponse {
	public final String responseText;
	public final int numInputTokens;
	public final int numOutputTokens;
	public final int totalTokens;
	public final String incompleteReason;
	public final String rawResponse;
	public final int responseCode;
	public String batchId; // Only used for batch responses.
	
	public OpenAIResponse(String responseText, int numInputTokens,
			int numOutputTokens, int totalTokens, String incompleteReason,
			String rawResponse, int responseCode) {
		
		this.responseText = responseText;
		this.numInputTokens = numInputTokens;
		this.numOutputTokens = numOutputTokens;
		this.totalTokens = totalTokens;
		this.incompleteReason = incompleteReason;
		this.rawResponse = rawResponse;
		this.responseCode = responseCode;
	}
	
	@Override
	public String toString() {
		StringBuilder s = new StringBuilder();
		
		s.append("Input tokens: " + numInputTokens + "\n");
		s.append("Output tokens: " + numOutputTokens + "\n");
		s.append("Total tokens: " + totalTokens + "\n");
		s.append("Incomplete Reason: " + incompleteReason + "\n");
		s.append("Response code: " + responseCode + "\n");
		s.append("Response: " + responseText + "\n");
		s.append("JSON: " + rawResponse + "\n");
		
		return s.toString();
	}
}
