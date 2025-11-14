package openAI;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Base64;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.plugins.jpeg.JPEGImageWriteParam;

// This is a data structure that holds information about a request to the OpenAI API

public class OpenAIPrompt {
	
	// How long to wait for the response to return milliseconds
	protected int socketReadTimeout = 12 * 1000;
	
	// The model to be used
	protected String modelName = null;
	
	// Optional parameters
	protected double temperature = -1;
	protected int maxResponseTokens = -1;
	
	// The reasoning effort to be used in this response
	protected String reasoningEffort = null;
	
	// The messages to the model
	protected ArrayList<ChatMessage> messages = new ArrayList<ChatMessage>(1);
	
	public void setTimeout(int seconds) {
		socketReadTimeout = seconds * 1000;
	}
	
	public void setTemperature(double temperature) {
		this.temperature = temperature;
	}
	
	public void setMaxResponseTokens(int maxTokens) {
		this.maxResponseTokens = maxTokens;
	}
	
	public void setModel(String modelName) {
		this.modelName = modelName;
	}
	
	public void setReasoningEffort(ReasoningEffort effort) {
		reasoningEffort = effort.toString();
	}
	
	public void addSystemMessage(String systemPrompt) {
		messages.add(new ChatMessage("system", systemPrompt));
	}
	
	public void addUserMessage(String userPrompt) {
		messages.add(new ChatMessage("user", userPrompt));
	}
	
	public void addDeveloperMessage(String developerPrompt) {
		messages.add(new ChatMessage("developer", developerPrompt));
	}
	
	public void addAssistantMessage(String assistantMessage) {
		messages.add(new ChatMessage("assistant", assistantMessage));
	}
	
	public void addImageToLastMessage(BufferedImage image, ImageDetail imageDetail) {
		
		final float compressionQuality = 0.65f;
		
		// Compress the image with JPG at a certain quality level.
		JPEGImageWriteParam jpegParams = new JPEGImageWriteParam(null);
		jpegParams.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
		jpegParams.setCompressionQuality(compressionQuality); // Quality range: [0, 1]
		
		final ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();

		String base64String;
		try {
			final ByteArrayOutputStream os = new ByteArrayOutputStream();
			
			// Specifies where the jpg image has to be written
			writer.setOutput(ImageIO.createImageOutputStream(os));
			
			// Writes the file with given compression level from your JPEGImageWriteParam instance
			writer.write(null, new IIOImage(image, null, null), jpegParams);
			
			// Close the writer
			os.close();
			writer.dispose();
			
			base64String = Base64.getEncoder().encodeToString(os.toByteArray());
		} catch (Exception e) {
			e.printStackTrace();
			if (writer != null) {
				writer.dispose();
			}
			return;
		}
		
		if (messages.size() == 0) {
			new Exception("There are no message to add an image to").printStackTrace();
			System.exit(1);
			return;
		}
		
		final ChatMessage lastMessage = messages.get(messages.size() - 1);
		if (lastMessage.role.equals("assistant")) {
			new Exception("Cannot add image to message with role 'assistant'").printStackTrace();
			System.exit(1);
			return;
		}
		
		// Add image data to the most recent message in the chat history
		lastMessage.images.add(base64String);
		lastMessage.imageDetails.add(imageDetail);
	}
}
