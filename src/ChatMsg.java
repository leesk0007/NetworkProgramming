import java.io.Serializable;

import javax.swing.ImageIcon;

// 서버, 클라이언트가 주고받는 메시지 객체 (10장 일반화된 채팅의 ChatMsg)
public class ChatMsg implements Serializable {
	public final static int MODE_LOGIN = 0x1;
	public final static int MODE_LOGOUT = 0x2;
	public final static int MODE_TX_STRING = 0x10;
	public final static int MODE_TX_FILE = 0x20;
	public final static int MODE_TX_IMAGE = 0x40;

	String userID;
	int mode;
	String message;
	ImageIcon image;
	long size;

	// 모든 필드 지정
	public ChatMsg(String userID, int code, String message, ImageIcon image, long size) {
		this.userID = userID;
		this.mode = code;
		this.message = message;
		this.image = image;
		this.size = size;
	}

	// 파일 크기 없는 메시지 (문자열, 이미지)
	public ChatMsg(String userID, int code, String message, ImageIcon image) {
		this(userID, code, message, image, 0);
	}

	// 로그인, 로그아웃 메시지
	public ChatMsg(String userID, int code) {
		this(userID, code, null, null);
	}
}
