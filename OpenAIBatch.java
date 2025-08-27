package openAI;

import java.util.HashSet;

// This structure holds a batch of prompts simply as a large String.

public class OpenAIBatch {
	
	private final static String apiUrlString = "/v1/chat/completions";
	
	private final StringBuilder fullFile = new StringBuilder();
	protected final String batchName;
	private final HashSet<String> uniqueIdMap = new HashSet<String>();
	private int approxTokenCount = 0;
	
	public OpenAIBatch(String name) {
		batchName = name;
	}
	
	public void addPrompt(OpenAIPrompt prompt, String uniqueID) {
		
		if (uniqueID.contains("\"") ||
			uniqueID.contains("\\") ||
			uniqueID.contains("/")  ||
			uniqueID.contains("\b") ||
			uniqueID.contains("\f") ||
			uniqueID.contains("\n") ||
			uniqueID.contains("\r") ||
			uniqueID.contains("\t")) {
			
			new Exception("Invalid character in customId").printStackTrace();
			System.exit(1);
		}
		
		// Force each customID to be unique.
		if (uniqueIdMap.contains(uniqueID)) {
			new Exception("Duplicate customID found: " + uniqueID).printStackTrace();
			System.exit(1);
		}
		uniqueIdMap.add(uniqueID);
		
		String newLine = OpenAI.createJSONStringFromPrompt(prompt);
		
		// Approximate the number of tokens in the inputs.
		approxTokenCount += estimateTokensInString(prompt.systemMessage);
		approxTokenCount += estimateTokensInString(prompt.userMessage);
		for (int i = 0; i < prompt.images.size(); i++) {
			if (prompt.imageDetails.get(i) == ImageDetail.LOW) {
				approxTokenCount += 85 * 9;
			} else {
				approxTokenCount += (85 + 170) * 9;
			}
		}
		
		fullFile.append("{\"custom_id\": \"" + uniqueID + "\", \"method\": \"POST\", \"url\": \"" +
				apiUrlString + "\", \"body\": " + newLine + "}\r\n");
	}
	
	// Return the estimated number of tokens in the input.
	public int getEstimatedInputTokens() {
		return approxTokenCount;
	}
	
	// Get the amount of data that would be uploaded for this batch, assuming ASCII encoding.
	public int getSizeInBytes() {
		return fullFile.length();
	}
	
	public String getName() {
		return batchName;
	}
	
	// Return the number of spaces in the string.
	private static int estimateTokensInString(String s) {
		if (s == null) {
			return 0;
		}
		
		int spaceCount = 0;
		boolean lastCharWasSpace = false;
		
		for (char c : s.toCharArray()) {
			if (c == ' ') {
				if (!lastCharWasSpace) {
					spaceCount++;
					lastCharWasSpace = true;
				}
			} else {
				lastCharWasSpace = false;
			}
		}

		return (int)(spaceCount * 1.45);
	}
	
	public String getFullText() {
		return fullFile.toString();
	}
}
