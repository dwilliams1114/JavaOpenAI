package openAI;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;

import javax.swing.JOptionPane;

import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;

// Created by Daniel Williams
// Created on August 10, 2024
// Last updated on November 26, 2025
// This is an API for accessing OpenAI's AI chat models.

public class OpenAI {
	
	private static String apiKey = null;

	protected final static String batchEndpoint = "/v1/responses";
	private final static String chatUrlString  = "https://api.openai.com/v1/responses";
	private final static String batchUrlString = "https://api.openai.com/v1/batches";
	private final static String filesUrlString = "https://api.openai.com/v1/files";
	
	private final static int batchApiTimeoutMs = 5 * 1000;

	/** Return the JSON request that will be sent directly to OpenAI.
	 * 
	 * @param prompt Prompt to send to OpenAI API
	 * @return Stringified JSON representing the given prompt.
	 */
	@SuppressWarnings("unchecked")
	public static String createJSONStringFromPrompt(OpenAIPrompt prompt) {
		
		if (prompt.modelName == null) {
			new Exception("Must set model name").printStackTrace();
			System.exit(1);
		}
		if (prompt.messages.size() == 0) {
			new Exception("Request must contain at least one message").printStackTrace();
			System.exit(1);
		}
		if (prompt.maxResponseTokens == -1) {
			prompt.maxResponseTokens = 256;
		}
		
		JSONObject rootJSON = new JSONObject();
		rootJSON.put("model", prompt.modelName);
		rootJSON.put("max_output_tokens", prompt.maxResponseTokens);
		if (prompt.temperature != -1) {
			rootJSON.put("temperature", prompt.temperature);
		}
		
		if (prompt.reasoningEffort != null) {
			JSONObject reasoningObj = new JSONObject();
			reasoningObj.put("effort", prompt.reasoningEffort);
			rootJSON.put("reasoning", reasoningObj);
		}
		
		ArrayList<JSONObject> messages = new ArrayList<JSONObject>();
		
		// Add all the messages
		for (ChatMessage message : prompt.messages) {
			
			Object contentsObject = null;
			
			if (message.images.size() > 0) {
				
				// Create a multi-modal content type:
				
				ArrayList<JSONObject> contents = new ArrayList<JSONObject>();
				
				JSONObject textContentJSON = new JSONObject();
				textContentJSON.put("type", "input_text");
				textContentJSON.put("text", message.content);
				
				contents.add(textContentJSON);
				
				for (int i = 0; i < message.images.size(); i++) {
					
					JSONObject imageContentJSON = new JSONObject();
					imageContentJSON.put("type", "input_image");
					imageContentJSON.put("image_url", "data:image/jpg;base64," + message.images.get(i));
					imageContentJSON.put("detail", message.imageDetails.get(i).toString());
					
					contents.add(imageContentJSON);
				}
			
				contentsObject = contents;
			} else {
				
				// Create a simple-form text message:
				contentsObject = message.content;
			}
			
			JSONObject messageJSON = new JSONObject();
			messageJSON.put("role", message.role);
			messageJSON.put("content", contentsObject);
			
			messages.add(messageJSON);
		}

		rootJSON.put("input", messages);
		
		return rootJSON.toString();
	}
	
	private static OpenAIResponse parseResponse(final String jsonString, final int responseCode) {
		
		if (jsonString == null) {
			return new OpenAIResponse(null, 0, 0, 0, null, null, responseCode);
		}
		
		JSONParser parser = new JSONParser();
		JSONObject json;
		try {
			json = (JSONObject)parser.parse(jsonString);
		} catch (Exception e) {
			e.printStackTrace();
			System.exit(1);
			return null;
		}
		
		JSONObject incompleteDetails = (JSONObject)json.get("incomplete_details");
		String incompleteReason = null;
		if (incompleteDetails != null) {
			incompleteReason = (String)incompleteDetails.get("reason");
		}
		JSONObject tokenData = (JSONObject)json.get("usage");
		long promptTokens = (Long)tokenData.get("input_tokens");
		long responseTokens = (Long)tokenData.get("output_tokens");
		long totalTokens = (Long)tokenData.get("total_tokens");
		JSONArray responseChoices = (JSONArray)json.get("output");
		JSONObject firstChoice = null;
		for (int i = 0; i < responseChoices.size(); i++) {
			JSONObject choice = (JSONObject)responseChoices.get(i);
			if (choice.get("content") != null) {
				firstChoice = choice;
				break;
			}
		}
		String responseText = null;
		if (firstChoice != null) {
			JSONArray contentList = (JSONArray)firstChoice.get("content");
			JSONObject firstContent = (JSONObject)contentList.get(0);
			responseText = (String)firstContent.get("text");
		}
		return new OpenAIResponse(responseText, (int)promptTokens, (int)responseTokens, (int)totalTokens,
				incompleteReason, jsonString, responseCode);
	}
	
	/*
	// Return the number of remaining tokens for the given API connection.
	// Extract this from the x-ratelimit metadata in the Http headers from OpenAI.
	private static int getRemainingTokensFromRequest(HttpURLConnection connection) {
		int tokensRemaining = Integer.MAX_VALUE;
		
		Map<String, List<String>> headers = connection.getHeaderFields();
		List<String> stringValue = headers.get("x-ratelimit-remaining-requests");
		if (stringValue != null) {
			int intValue = Integer.parseInt(stringValue.get(0));
			if (intValue <= 0) {
				tokensRemaining = 0;
			}
		}
		stringValue = headers.get("x-ratelimit-remaining-tokens");
		if (stringValue != null) {
			int intValue = Integer.parseInt(stringValue.get(0));
			tokensRemaining = Math.min(tokensRemaining, intValue);
		}
		
		return tokensRemaining;
	}
	*/
	
	/** Return a string that is the AI's response to the prompt.
	 * 
	 * @param prompt Prompt to send to OpenAI API
	 * @return Response from the API, including text and metadata.
	 */
	public static OpenAIResponse getLLMResponse(OpenAIPrompt prompt) {
		
		if (apiKey == null) {
			new Exception("Must set API key").printStackTrace();
			System.exit(1);
		}
		
		String jsonInputString = createJSONStringFromPrompt(prompt);
		
		int responseCode = -999;
		String responseString = null;
		try {
			URL url = new URI(chatUrlString).toURL();
			HttpURLConnection connection = (HttpURLConnection) url.openConnection();
			connection.setReadTimeout(prompt.socketReadTimeout);
			connection.setRequestMethod("POST");
			connection.setRequestProperty("Content-Type", "application/json");
			connection.setRequestProperty("Authorization", "Bearer " + apiKey);
			connection.setDoOutput(true);
			
			// Send the data
			byte[] input = jsonInputString.getBytes("utf-8");
			OutputStream os = connection.getOutputStream();
			os.write(input, 0, input.length);
			os.close();
			
			responseCode = connection.getResponseCode();
			
			/* TODO consider this code for easy debugging:
			InputStream inputStream;
	        if (responseCode >= 400) {
	            inputStream = connection.getErrorStream();
	        } else {
	            inputStream = connection.getInputStream();
	        }
			*/
			
			// Extract and print all response headers
			//final int tokensRemaining = getRemainingTokensFromRequest(connection);
			
			BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream(), "utf-8"));
			StringBuilder response = new StringBuilder();
			String responseLine;
			while ((responseLine = br.readLine()) != null) {
				response.append(responseLine);
			}
			br.close();
			responseString = response.toString();
			
			connection.disconnect();
			
		} catch (Exception e) {
			e.printStackTrace();
		}
		
		if (responseString == null) {
			System.err.println("OpenAI returned code " + responseCode);
		}

		return parseResponse(responseString, responseCode);
	}
	
	/** Upload and enqueue a batch of prompts for processing.
	 * Return the id of the file generated by OpenAI.
	 * 
	 * @param batch Batch containing multiple prompts to process as a single batch request.
	 * @return Return the Batch ID generated by OpenAI on success, otherwise null.
	 */
	public static String enqueueBatch(OpenAIBatch batch) {
		
		final String boundary = "****" + System.currentTimeMillis();
		final String lineFeed = "\r\n";
		final String purpose = "batch";
		
		String responseString = null;
		
		try {
			URL url = new URI(filesUrlString).toURL();
			HttpURLConnection connection = (HttpURLConnection) url.openConnection();
			connection.setReadTimeout(batchApiTimeoutMs);
			connection.setRequestMethod("POST");
			connection.setRequestProperty("Authorization", "Bearer " + apiKey);
			connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
			connection.setDoOutput(true);
			
			OutputStream os = connection.getOutputStream();
			
			PrintWriter writer = new PrintWriter(new OutputStreamWriter(os, "UTF-8"), true);
			
			// Add the "purpose" field
			writer.append("--" + boundary).append(lineFeed);
			writer.append("Content-Disposition: form-data; name=\"purpose\"").append(lineFeed);
			writer.append("Content-Type: text/plain; charset=UTF-8").append(lineFeed);
			writer.append(lineFeed);
			writer.append(purpose).append(lineFeed);
			writer.flush();
			
			// Add the file field
			writer.append("--" + boundary).append(lineFeed);
			writer.append("Content-Disposition: form-data; name=\"file\"; filename=\"" + batch.batchName + "\"").append(lineFeed);
			writer.append("Content-Type: application/jsonl").append(lineFeed);
			writer.append(lineFeed);
			writer.flush();
			
			// Send the data
			byte[] input = batch.getFullText().getBytes("utf-8");
			os.write(input, 0, input.length);
			os.flush();
			
			writer.append(lineFeed).flush();
			writer.append("--" + boundary + "--").append(lineFeed);
			writer.flush();
			
			os.flush();
			os.close();
			
			int responseCode = connection.getResponseCode();
			
			// Get the response
			BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream(), "utf-8"));
			StringBuilder response = new StringBuilder();
			String responseLine;
			while ((responseLine = br.readLine()) != null) {
				response.append(responseLine);
			}
			br.close();
			responseString = response.toString();
			
			if (responseCode != 200) {
				System.err.println("File upload response code: " + responseCode);
			}
			
			writer.close();
			connection.disconnect();
			
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
		
		// Extract the file ID from the response.
		JSONParser parser = new JSONParser();
		JSONObject fileJSON;
		try {
			fileJSON = (JSONObject)parser.parse(responseString);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
		final String fileId = (String)fileJSON.get("id");
		
		// Wait a moment for OpenAI to save the file
		try {
			Thread.sleep(10);
		} catch (Exception e) {
			e.printStackTrace();
		}
		
		String batchID = enqueueBatchForFile(fileId);
		
		// Success
		return batchID;
	}
	
	/** Enqueue a batch process for the given file, assuming it is already uploaded.
	 * 
	 * @param fileId The ID of the file (for example, "file-XXXXXXXXXX")
	 * @return The newly created batch ID.
	 */
	public static String enqueueBatchForFile(final String fileId) {
		
		// Enqueue the batch file for processing in the 24 hour window.
		String responseString = null;
		try {
			URL url = new URI(batchUrlString).toURL();
			HttpURLConnection connection = (HttpURLConnection) url.openConnection();
			connection.setReadTimeout(batchApiTimeoutMs);
			connection.setRequestMethod("POST");
			connection.setRequestProperty("Content-Type", "application/json");
			connection.setRequestProperty("Authorization", "Bearer " + apiKey);
			connection.setDoOutput(true);
			
			final String jsonInputString = "{"
					+ "\"input_file_id\": \"" + fileId + "\","
					+ "\"endpoint\": \"" + batchEndpoint + "\","
					+ "\"completion_window\": \"24h\""
					+ "}";
			
			// Send the data
			byte[] input = jsonInputString.getBytes("utf-8");
			OutputStream os = connection.getOutputStream();
			os.write(input, 0, input.length);
			os.close();
			
			int responseCode = connection.getResponseCode();
			
			BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream(), "utf-8"));
			StringBuilder response = new StringBuilder();
			String responseLine;
			while ((responseLine = br.readLine()) != null) {
				response.append(responseLine);
			}
			br.close();
			responseString = response.toString();
			
			connection.disconnect();
			
			if (responseCode != 200) {
				System.err.println("Batch enqueue response code: " + responseCode);
			}
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
		
		// Extract the Batch ID from the JSON response.
		JSONParser parser = new JSONParser();
		JSONObject batchJson;
		try {
			batchJson = (JSONObject)parser.parse(responseString);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
		final String batchID = (String)batchJson.get("id");
		
		return batchID;
	}
	
	// Return the info object for an OpenAI batch.
	private static JSONObject getBatchInfo(final String batchID) {
		
		// Get the status of the given batch.
		String responseString = null;
		long retryDelayMs = 5000;
		while (true) {
			try {
				URL url = new URI(batchUrlString + "/" + batchID).toURL();
				HttpURLConnection connection = (HttpURLConnection) url.openConnection();
				connection.setReadTimeout(batchApiTimeoutMs);
				connection.setRequestMethod("GET");
				connection.setRequestProperty("Authorization", "Bearer " + apiKey);
				connection.setDoOutput(true);
				
				int responseCode = connection.getResponseCode();
				
				BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream(), "utf-8"));
				StringBuilder response = new StringBuilder();
				String responseLine;
				while ((responseLine = br.readLine()) != null) {
					response.append(responseLine);
				}
				br.close();
				responseString = response.toString();
				
				connection.disconnect();
				
				if (responseCode != 200) {
					System.err.println("Batch status response code: " + responseCode);
				}
			} catch (SocketTimeoutException e) {
				e.printStackTrace();
				
				System.err.println("Retrying in " + (retryDelayMs / 1000) + " seconds...");
				try {
					Thread.sleep(retryDelayMs);
				} catch (Exception e2) {
					e2.printStackTrace();
				}
				retryDelayMs *= 2;
			} catch (Exception e) {
				e.printStackTrace();
				return null;
			}
			
			// If we got a good response, then we're done.
			if (responseString != null) {
				break;
			}
		}
		
		// Extract the file ID from the response.
		JSONParser parser = new JSONParser();
		JSONObject batchJSON;
		try {
			batchJSON = (JSONObject)parser.parse(responseString);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
		
		return batchJSON;
	}
	
	/** Retrieve the status of a batch.
	 * 
	 * @param batchID Batch to query for status.
	 * @return The status of the batch.
	 */
	public static BatchStatus getBatchStatus(final String batchID) {
		
		final JSONObject batchJSON = getBatchInfo(batchID);
		if (batchJSON == null) {
			return null;
		}
		
		// Convert the OpenAI status to an enum.
		BatchStatus completionStatus = BatchStatus.UNKNOWN;
		final String status = (String)batchJSON.get("status");
		if (status.equals("completed")) {
			completionStatus = BatchStatus.COMPLETED;
		} else if (status.equals("expired")) {
			completionStatus = BatchStatus.FAILED_EXPIRED;
		} else if (status.equals("cancelled")) {
			completionStatus = BatchStatus.FAILED_CANCELED;
		} else if (status.equals("failed")) {
			completionStatus = BatchStatus.FAILED_UNKNOWN;
			
			final JSONObject data = (JSONObject)batchJSON.get("errors");
			final JSONArray errors = (JSONArray)data.get("data");
			if (errors != null && errors.size() > 0) {
				final JSONObject error1 = (JSONObject)errors.get(0);
				final String errorCode = (String)error1.get("code");
				if (errorCode.equals("token_limit_exceeded")) {
					completionStatus = BatchStatus.FAILED_TOKEN_LIMIT;
				} else if (errorCode.equals("insufficient_quota")) {
					completionStatus = BatchStatus.FAILED_QUOTA;
				} else if (errorCode.equals("context_length_exceeded")) {
					completionStatus = BatchStatus.FAILED_CONTEXT_LENGTH;
				}
			}
		} else if (status.equals("in_progress") ||
					status.equals("cancelling") ||
					status.equals("finalizing") ||
					status.equals("validating")) {
			completionStatus = BatchStatus.IN_PROGRESS;
		}
		
		return completionStatus;
	}
	
	/** Return a the pair of files {input, output} associated with the given batch ID.
	 * 
	 * @param batchID The batch to find.
	 * @return String array containing {inputFileName, outputFileName}.
	 */
	public static String[] getInputAndOutputFilesForBatch(final String batchID) {
		
		final JSONObject batchJSON = getBatchInfo(batchID);
		if (batchJSON == null) {
			return null;
		}
		
		final String inputFileId = (String)batchJSON.get("input_file_id");
		final String outputFileId = (String)batchJSON.get("output_file_id");
		
		return new String[] {inputFileId, outputFileId};
	}
	
	/** Return a list of all file IDs from every batch that was submitted after the given Unix timestamp.
	 * 
	 * @param secondsUnix Timestamp in seconds since Unix epoch, used to filter files.
	 * @param maxBatchCount Maximum number of file IDs to return
	 * @return Array of file IDs.
	 */
	public static String[] listFileIdsFromBatchesAfterDate(final long secondsUnix, int maxBatchCount) {
		if (maxBatchCount < 1 || maxBatchCount > 100) {
			new Exception("Batch count must be in [1, 100], got " + maxBatchCount).printStackTrace();
			System.exit(1);
		}
		
		if (secondsUnix > 1723770511L * 10) {
			new Exception("Unix time out of bounds: " + secondsUnix).printStackTrace();
			System.exit(1);
		}
		
		String responseString = null;
		try {
			URL url = new URI(batchUrlString + "?limit=" + maxBatchCount).toURL();
			HttpURLConnection connection = (HttpURLConnection) url.openConnection();
			connection.setReadTimeout(batchApiTimeoutMs);
			connection.setRequestMethod("GET");
			connection.setRequestProperty("Authorization", "Bearer " + apiKey);
			
			int responseCode = connection.getResponseCode();
			
			/*
			// Extract the usage limits from the Http headers
			Map<String, List<String>> headers = connection.getHeaderFields();
			for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
				String key = entry.getKey();
				if (key != null && key.startsWith("x-ratelimit")) {
					int value = Integer.parseInt(entry.getValue().get(0));
					print(key + ": " + value);
				}
			}
			//*/
			
			// Read the response from the connection.
			BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream(), "utf-8"));
			StringBuilder response = new StringBuilder();
			String responseLine;
			while ((responseLine = br.readLine()) != null) {
				response.append(responseLine);
			}
			br.close();
			responseString = response.toString();
			
			connection.disconnect();
			
			if (responseCode != 200) {
				System.err.println("File listing response code: " + responseCode);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		
		if (responseString == null) {
			return null;
		}
		
		// Parse the response into a JSON structure.
		JSONParser parser = new JSONParser();
		JSONObject responseJSON;
		try {
			responseJSON = (JSONObject)parser.parse(responseString);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
		JSONArray arrayJSON = (JSONArray)responseJSON.get("data");
		
		// Count the number of batches dispatched after the given timestamp
		int batchCount = 0;
		for (int i = 0; i < arrayJSON.size(); i++) {
			JSONObject batchJSON = (JSONObject)arrayJSON.get(i);
			Long creationTime = (Long)batchJSON.get("created_at");
			if (creationTime >= secondsUnix) {
				batchCount++;
			}
		}
		
		// List all the files that these batches produced.
		String[] fileIds = new String[batchCount];
		int batchIndex = 0;
		for (int i = 0; i < arrayJSON.size(); i++) {
			JSONObject batchJSON = (JSONObject)arrayJSON.get(i);
			Long creationTime = (Long)batchJSON.get("created_at");
			if (creationTime >= secondsUnix) {
				String outputFileId = (String)batchJSON.get("output_file_id");
				fileIds[batchIndex] = outputFileId;
				batchIndex++;
			}
		}
		
		return fileIds;
	}
	
	/** Retrieve the contents of the given fileId.
	 * Assuming this is a batch file, return the responses from the LLM.
	 * 
	 * @param fileId File to retrieve.
	 * @return LLM responses parsed from the file, or null on error.
	 */
	public static OpenAIResponse[] getBatchFileContents(final String fileId) {
		
		if (fileId == null || fileId.isEmpty()) {
			new Exception("Null or blank fileId not allowed").printStackTrace();
			System.exit(1);
		}
		
		String responseString = null;
		try {
			URL url = new URI(filesUrlString + "/" + fileId + "/content").toURL();
			HttpURLConnection connection = (HttpURLConnection) url.openConnection();
			connection.setReadTimeout(batchApiTimeoutMs);
			connection.setRequestMethod("GET");
			connection.setRequestProperty("Authorization", "Bearer " + apiKey);
			
			int responseCode = connection.getResponseCode();
			
			// Read the response from the connection.
			BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream(), "utf-8"));
			StringBuilder response = new StringBuilder();
			String responseLine;
			while ((responseLine = br.readLine()) != null) {
				response.append(responseLine);
			}
			br.close();
			responseString = response.toString();
			
			connection.disconnect();
			
			if (responseCode != 200) {
				System.err.println("File download response code: " + responseCode);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		
		if (responseString == null) {
			return null;
		}
		
		final String[] responseLines = responseString.split("\\}\\{\"id\":");
		OpenAIResponse[] responses = new OpenAIResponse[responseLines.length];
		
		// Parse out each line of the file as a separate response.
		for (int i = 0; i < responseLines.length; i++) {
			String line = responseLines[i];
			if (line.startsWith("{")) {
				line = line.substring(1);
			}
			if (line.endsWith("}")) {
				line = line.substring(0, line.length() - 1);
			}
			
			final String customIdToken = "custom_id\": \"";
			final int customIdStartIndex = line.indexOf(customIdToken) + customIdToken.length();
			final int customIdEndIndex = line.indexOf("\",", customIdStartIndex);
			
			final String customId = line.substring(customIdStartIndex, customIdEndIndex);
			
			final String responseToken = "body\": ";
			final int responseStartIndex = line.indexOf(responseToken) + responseToken.length();
			final int responseEndIndex = line.lastIndexOf('}');
			final String responseJSON = line.substring(responseStartIndex, responseEndIndex);
			
			final int http200 = 200;
			responses[i] = parseResponse(responseJSON, http200);
			responses[i].batchId = customId;
		}
		
		return responses;
	}
	
	/** Delete all files on the OpenAI account.
	 * This will ask for manual confirmation before deleting.
	 */
	public static void deleteAllFiles() {
		
		// Get the status of the given batch.
		String responseString = null;
		try {
			URL url = new URI(filesUrlString).toURL();
			HttpURLConnection connection = (HttpURLConnection) url.openConnection();
			connection.setReadTimeout(batchApiTimeoutMs);
			connection.setRequestMethod("GET");
			connection.setRequestProperty("Authorization", "Bearer " + apiKey);
			connection.setDoOutput(true);
			
			int responseCode = connection.getResponseCode();
			
			BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream(), "utf-8"));
			StringBuilder response = new StringBuilder();
			String responseLine;
			while ((responseLine = br.readLine()) != null) {
				response.append(responseLine);
			}
			br.close();
			responseString = response.toString();
			
			connection.disconnect();
			
			if (responseCode != 200) {
				System.err.println("List status response code: " + responseCode);
			}
		} catch (Exception e) {
			e.printStackTrace();
			return;
		}
		
		// Extract the file ID from the response.
		JSONParser parser = new JSONParser();
		JSONObject filesJSON;
		try {
			filesJSON = (JSONObject)parser.parse(responseString);
		} catch (Exception e) {
			e.printStackTrace();
			return;
		}
		final JSONArray data = (JSONArray)filesJSON.get("data");
		
		// Ask for confirmation of deletion
		int numFiles = data.size();
		int confirmResponse = JOptionPane.showConfirmDialog(null,
				"Are you sure you want to delete " + numFiles + " files?",
				"Confirm Deletion", JOptionPane.OK_CANCEL_OPTION);
		
		if (confirmResponse != JOptionPane.OK_OPTION) {
			print("Canceling");
			return;
		}
		
		// Delete all the files
 		for (int i = 0; i < numFiles; i++) {
 			JSONObject fileObject = (JSONObject)data.get(i);
 			final String fileId = (String)fileObject.get("id");
 			final String fileName = (String)fileObject.get("filename");
 			print("Deleting " + fileName + " " + fileId);
 			
 			try {
 				URL url = new URI(filesUrlString + "/" + fileId).toURL();
 				HttpURLConnection connection = (HttpURLConnection) url.openConnection();
 				connection.setReadTimeout(batchApiTimeoutMs);
 				connection.setRequestMethod("DELETE");
 				connection.setRequestProperty("Authorization", "Bearer " + apiKey);
 				connection.setDoOutput(true);
 				
 				int responseCode = connection.getResponseCode();
 				
 				BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream(), "utf-8"));
 				StringBuilder response = new StringBuilder();
 				String responseLine;
 				while ((responseLine = br.readLine()) != null) {
 					response.append(responseLine);
 				}
 				br.close();
 				responseString = response.toString();
 				
 				connection.disconnect();
 				
 				boolean successfullDelete = responseString.contains("\"deleted\": true");
 				
 				// If we had an error
 				if (responseCode != 200 || !successfullDelete) {
 					System.err.println("Failed to delete file. Response: " + responseCode);
 				}
 			} catch (Exception e) {
 				e.printStackTrace();
 				return;
 			}
 		}
 		
 		print("Finished deleting files.");
	}
	
	/** Delete the file with the given id. Return true on success.
	 * 
	 * @param fileId File ID to delete.
	 * @return Boolean indicating success or not.
	 */
	public static boolean deleteFile(String fileId) {
		if (fileId == null) {
			System.err.println("fileId was null!");
			return false;
		}
		
		try {
			URL url = new URI(filesUrlString + "/" + fileId).toURL();
			HttpURLConnection connection = (HttpURLConnection) url.openConnection();
			connection.setReadTimeout(batchApiTimeoutMs);
			connection.setRequestMethod("DELETE");
			connection.setRequestProperty("Authorization", "Bearer " + apiKey);
			connection.setDoOutput(true);
			
			int responseCode = connection.getResponseCode();
			
			BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream(), "utf-8"));
			StringBuilder response = new StringBuilder();
			String responseLine;
			while ((responseLine = br.readLine()) != null) {
				response.append(responseLine);
			}
			br.close();
			String responseString = response.toString();
			
			connection.disconnect();
			
			boolean successfullDelete = responseString.contains("\"deleted\": true");
			
			// If we had an error
			if (responseCode != 200 || !successfullDelete) {
				System.err.println("Failed to delete file. Response: " + responseCode);
				return false;
			}
		} catch (Exception e) {
			e.printStackTrace();
			return false;
		}
		
		return true; // Success
	}
	
	/**
	 * Set the API key used for all requests.
	 * @param key API key string.
	 */
	public static void setAPIKey(String key) {
		apiKey = key;
	}
	
	static void print(Object o) {
		System.out.println(o);
	}
}
