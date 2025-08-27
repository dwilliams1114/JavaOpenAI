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
	
	// The model to be used
	protected String modelName = null;
	
	// Optional parameters
	protected double temperature = -1;
	protected int maxResponseTokens = -1;
	
	// The messages to the model
	protected String systemMessage = null;
	protected String userMessage = null;
	protected ArrayList<String> images = new ArrayList<String>();
	protected ArrayList<ImageDetail> imageDetails = new ArrayList<ImageDetail>();
	
	public void setTemperature(double temperature) {
		this.temperature = temperature;
	}
	
	public void setMaxResponseTokens(int maxTokens) {
		this.maxResponseTokens = maxTokens;
	}
	
	public void setModel(String modelName) {
		this.modelName = modelName;
	}
	
	public void setSystemPrompt(String systemPrompt) {
		this.systemMessage = systemPrompt;
	}
	
	public void setUserPrompt(String userPrompt) {
		this.userMessage = userPrompt;
	}
	
	public void addImage(BufferedImage image, ImageDetail imageDetail) {
		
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
		
		images.add(base64String);
		imageDetails.add(imageDetail);
	}
}
