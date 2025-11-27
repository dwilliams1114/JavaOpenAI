package openAI;

public enum ReasoningEffort {
	NONE("none"),
	LOW("low"),
	MEDIUM("medium"),
	HIGH("high");
	
	private final String str;
	
	private ReasoningEffort(String s) {
		str = s;
	}
	
	@Override
	public String toString() {
		return str;
	}
}
