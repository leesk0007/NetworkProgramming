import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

// 이모티콘, 사진, 효과음 파일을 ChatMsg 객체로 주고받는 연결
public class ObjSocket {

    // 보내는 종류 (message 맨 앞에 붙임)
    public static final String KIND_IMAGE = "IMAGE";
    public static final String KIND_SOUND = "SOUND";

    private String serverIp;
    private int serverPort;
    private Socket socket;
    private ObjectOutputStream out;
    // 파일 내용은 객체 스트림 밑의 bis, bos 로 따로 주고받음
    private BufferedOutputStream bos;
    private BufferedInputStream bis;
    private ClientGUI gui;
    private String uid;
    private Thread receiveThread;

    // gui 객체랑 서버 정보 저장
    public ObjSocket(ClientGUI gui, String serverIp, int serverPort) {
        this.gui = gui;
        this.serverIp = serverIp;
        this.serverPort = serverPort;
    }

    // 서버 연결 후 로그인 모드 전송
    public boolean connect(String uid) {
        this.uid = uid;
        try {
            socket = new Socket(serverIp, serverPort);
            bos = new BufferedOutputStream(socket.getOutputStream());
            out = new ObjectOutputStream(bos);
            out.flush();
            bis = new BufferedInputStream(socket.getInputStream());

            send(new ChatMsg(uid, ChatMsg.MODE_LOGIN));

            receiveThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    receiveMessage();
                }
            });
            receiveThread.start();
            return true;
        } catch (IOException e) {
            System.err.println("[이미지 연결] 서버 연결 실패: " + e.getMessage());
            return false;
        }
    }

    // ChatMsg 객체 하나 전송
    public void send(ChatMsg msg) {
        if (out == null) {
            return;
        }
        try {
            out.writeObject(msg);
            out.flush();
        } catch (IOException e) {
            System.err.println("[이미지 연결] 전송 오류: " + e.getMessage());
        }
    }

    // 이미지 모드로 전송 (종류|방번호|파일명 + 그림)
    public void sendImage(String kind, String roomId, String fileName, ImageIcon icon) {
        send(new ChatMsg(uid, ChatMsg.MODE_TX_IMAGE, kind + Protocol.DELIM + roomId + Protocol.DELIM + fileName, icon));
    }

    // 파일 이름/크기를 먼저 보내고 내용은 bos 로 1024 바이트씩 보냄
    public void sendFile(String kind, String roomId, File file) {
        if (out == null) {
            return;
        }
        try {
            BufferedInputStream fis = new BufferedInputStream(new FileInputStream(file));
            String fileName = file.getName();
            long size = file.length();
            send(new ChatMsg(uid, ChatMsg.MODE_TX_FILE, kind + Protocol.DELIM + roomId + Protocol.DELIM + fileName, null, size));

            byte[] buffer = new byte[1024];
            int nRead;
            while ((nRead = fis.read(buffer)) != -1) {
                bos.write(buffer, 0, nRead);
            }
            bos.flush();
            fis.close();
        } catch (IOException e) {
            System.err.println("[이미지 연결] 파일 전송 오류: " + e.getMessage());
        }
    }

    // jar 안에 있는 파일 보내기 (크기를 몰라서 큰 배열에 다 읽고 보냄)
    public void sendFile(String kind, String roomId, String fileName, InputStream is) {
        if (out == null) {
            return;
        }
        try {
            byte[] buffer = new byte[1000000];
            int total = 0;
            int nRead;
            while ((nRead = is.read(buffer, total, buffer.length - total)) > 0) {
                total = total + nRead;
            }
            is.close();
            send(new ChatMsg(uid, ChatMsg.MODE_TX_FILE, kind + Protocol.DELIM + roomId + Protocol.DELIM + fileName, null, total));
            bos.write(buffer, 0, total);
            bos.flush();
        } catch (IOException e) {
            System.err.println("[이미지 연결] 파일 전송 오류: " + e.getMessage());
        }
    }

    // 서버에서 오는 이미지, 파일 받기
    private void receiveMessage() {
        try {
            ObjectInputStream in = new ObjectInputStream(bis);
            ChatMsg msg;
            while ((msg = (ChatMsg) in.readObject()) != null) {
                if (msg.mode == ChatMsg.MODE_TX_IMAGE) {
                    System.out.println("[이미지 수신] " + msg.userID + " " + msg.message);
                    final ChatMsg imgMsg = msg;
                    final String[] tokens = msg.message.split(Protocol.SEP);
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            gui.onImage(imgMsg.userID, tokens[0], tokens[2], imgMsg.image);
                        }
                    });
                } else if (msg.mode == ChatMsg.MODE_TX_FILE) {
                    System.out.println("[파일 수신] " + msg.userID + " " + msg.message + " " + msg.size);
                    // 파일 크기만큼 bis 에서 바이트 받기
                    final byte[] data = new byte[(int) msg.size];
                    int total = 0;
                    while (total < data.length) {
                        int nRead = bis.read(data, total, data.length - total);
                        if (nRead == -1) {
                            break;
                        }
                        total = total + nRead;
                    }
                    final ChatMsg fileMsg = msg;
                    final String[] tokens = msg.message.split(Protocol.SEP);
                    // 효과음이면 받은 내용 그대로 재생
                    if (tokens[0].equals(KIND_SOUND)) {
                        playData(data);
                    }
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            gui.onFile(fileMsg.userID, tokens[0], tokens[2], data);
                        }
                    });
                }
            }
        } catch (Exception e) {
            System.err.println("[이미지 연결] 연결 끊김: " + e.getMessage());
        }
    }

    // 받은 효과음 바이트를 소리로 재생
    private void playData(final byte[] data) {
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    AudioInputStream audioStream = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data));
                    Clip clip = AudioSystem.getClip();
                    clip.open(audioStream);
                    clip.start();
                } catch (Exception e) {
                    System.err.println("[이미지 연결] 받은 효과음 재생 실패: " + e.getMessage());
                }
            }
        });
        thread.start();
    }

    // 로그아웃 모드 보내고 소켓 닫기
    public void disconnect() {
        if (socket == null) {
            return;
        }
        send(new ChatMsg(uid, ChatMsg.MODE_LOGOUT));
        try {
            out.close();
            socket.close();
        } catch (IOException e) {
            System.err.println("[이미지 연결] 닫기 오류: " + e.getMessage());
        }
        socket = null;
        out = null;
    }
}
