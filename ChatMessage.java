package openAI;

import java.util.ArrayList;

// This class represents a single message in a chain of chat.

public class ChatMessage {
	protected final String role;
	protected final String content;
	protected ArrayList<String> images = new ArrayList<String>();
	protected ArrayList<ImageDetail> imageDetails = new ArrayList<ImageDetail>();
	
	public ChatMessage(final String role, final String content) {
		this.role = role;
		this.content = content;
	}
}
