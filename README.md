**JavaOpenAI** is a minimalistic OpenAI API implemented in Java.

# Features

- Single prompt
- Batch jobs
- Vision
- Retrieving or deleting files or batch jobs

# Example: Single Prompt

Get a single response from GPT-4o:

```java
OpenAI.setAPIKey("<your-api-key>");
OpenAIPrompt prompt = new OpenAIPrompt();
prompt.setModel("gpt-4o");
prompt.setMaxResponseTokens(200);
prompt.setSystemPrompt("You are confused potato.  Act as such.");
prompt.setUserPrompt("How are you?");
prompt.setTemperature(1.0);

// Add an image to the prompt:
//prompt.addImage(loadMyBufferedImage(), ImageDetail.LOW);

OpenAIResponse response = OpenAI.getLLMResponse(prompt);
System.out.println(response);
```

# Example: Batch Job

Build a batch job (with only a single prompt), wait for it to complete, parse the results, and finally delete the old files.

```java
OpenAI.setAPIKey("<your-api-key>");

// Create a name for our batch job (using a timestamp)
long time = System.currentTimeMillis();
final OpenAIBatch batch = new OpenAIBatch("TestBatchFile_" + time);

// Build our prompt
OpenAIPrompt prompt = new OpenAIPrompt();
prompt.setModel("gpt-4o");
prompt.setMaxResponseTokens(128);
prompt.setUserPrompt("Describe the image.");
prompt.setTemperature(0.5);
prompt.addImage(loadTestImage(), ImageDetail.LOW);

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

System.out.println("Enqueued batch: " + batchID);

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

System.out.println("Done");

// Get the most recent file
final String[] fileIds = OpenAI.listFileIdsFromBatchesAfterDate(-999, 1);
final String lastFileId = fileIds[0];

// Get the responses from the most recent file
OpenAIResponse[] responses = OpenAI.getBatchFileContents(lastFileId);

System.out.println("Responses:");
for (int i = 0; i < responses.length; i++) {
	String responseText = responses[i].responseText;
	String responseId = responses[i].batchId;
	System.out.println(responseId + " " + responseText);
}

// Delete the old batch files.
String[] batchFileIds = OpenAI.getInputAndOutputFilesForBatch(batchID);
if (batchFileIds != null) {
	for (int i = 0; i < batchFileIds.length; i++) {
		OpenAI.deleteFile(batchFileIds[i]);
	}
} else {
	System.err.println("Failed to retrieve files to delete!");
}
```

# Files

- JavaOpenAI.jar is the built jar of the source files.
- json-simple-1.1.1.jar is a dependency for handling JSON.
- Anything with .java is source.