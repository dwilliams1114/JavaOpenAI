package openAI;

public enum ImageDetail {
	HIGH("high"),
	LOW("low"),
	AUTO("auto");
	
	private final String str;
	
	private ImageDetail(String s) {
		str = s;
	}
	
	@Override
	public String toString() {
		return str;
	}
}
