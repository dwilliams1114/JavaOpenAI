package openAI;

import java.awt.image.BufferedImage;

// Created by Daniel Williams
// Created on August 10, 2024
// Last updated on November 12, 2025
// This class is used for testing the APIs for OpenAI's chat models.

public class APITest {
	
	private static final String apiKey = "<your-api-key>";
	
	public static void main(String[] args) {
		
		OpenAI.setAPIKey(apiKey);
		
		// Create a batch request and wait for it to finish
		//doBatch();
		
		// Get a single response from the LLM
		doSinglePrompt();
	}
	
	static void doSinglePrompt() {
		OpenAIPrompt prompt = new OpenAIPrompt();
		prompt.setModel("gpt-4o-mini");
		prompt.setMaxResponseTokens(200);
		prompt.addSystemMessage("You are confused potato.  Act as such.");
		prompt.addUserMessage("How are you?");
		prompt.setTemperature(0.5);
		
		// Add an image to the prompt:
		//prompt.addImageToLastMessage(loadTestImage(), ImageDetail.LOW);
		
		OpenAIResponse response = OpenAI.getLLMResponse(prompt);
		print(response);
	}
	
	static void doBatch() {
		
		// Create a name for our batch job (using a timestamp)
		long time = System.currentTimeMillis();
		final OpenAIBatch batch = new OpenAIBatch("TestBatchFile_" + time);
		
		// Build our prompt
		OpenAIPrompt prompt = new OpenAIPrompt();
		prompt.setModel("gpt-5-mini");
		prompt.setMaxResponseTokens(128);
		prompt.addUserMessage("Describe the image.");
		prompt.addImageToLastMessage(loadTestImage(), ImageDetail.LOW);

		// Add all our prompts to the batch
		int promptNum = 0;
		batch.addPrompt(prompt, "Prompt_" + promptNum + "_" + time);
		//promptNum++;
		//batch.addPrompt(...)
		//promptNum++;
		//batch.addPrompt(...)
		//... add as many queries as you want here ...
		
		// Submit request to OpenAI
		final String batchID = OpenAI.enqueueBatch(batch);
		
		print("Enqueued batch: " + batchID);
		
		// Wait until the batch has completed
		while (true) {
			try {
				Thread.sleep(1000 * 10);
			} catch (Exception e) {}
			
			BatchStatus status = OpenAI.getBatchStatus(batchID);
			if (status == BatchStatus.COMPLETED) {
				break;
			} else if (status != BatchStatus.IN_PROGRESS) {
				System.err.println("Batch failed with status: " + status);
				break;
			}
		}
		
		print("Done");
		
		// Get the most recent file
		final String[] fileIds = OpenAI.listFileIdsFromBatchesAfterDate(-999, 1);
		final String lastFileId = fileIds[0];
		
		// Get the responses from the most recent file
		OpenAIResponse[] responses = OpenAI.getBatchFileContents(lastFileId);
		
		print("Responses:");
		for (int i = 0; i < responses.length; i++) {
			String responseText = responses[i].responseText;
			String responseId = responses[i].batchId;
			print(responseId + " " + responseText);
		}
		
		// Delete the old batch files.
		deleteBatchFiles(batchID);
	}
	
	static void deleteBatchFiles(String batchID) {
		String[] batchFileIds = OpenAI.getInputAndOutputFilesForBatch(batchID);
		if (batchFileIds != null) {
			for (int i = 0; i < batchFileIds.length; i++) {
				OpenAI.deleteFile(batchFileIds[i]);
			}
		} else {
			System.err.println("Failed to retrieve files to delete!");
		}
	}
	
	static BufferedImage loadTestImage() {
		java.awt.image.BufferedImage testImage1 = null;
		try {
			testImage1 = javax.imageio.ImageIO.read(new java.io.File("D:\\Pictures\\Toy Images\\Battleship Battle Guy 1.png"));
		} catch (Exception e) {
			e.printStackTrace();
		}
		return testImage1;
	}
	
	static void print(Object o) {
		System.out.println(o);
	}
}
