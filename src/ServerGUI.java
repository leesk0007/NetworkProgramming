import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.Date;
import java.util.Random;
import java.util.Vector;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public class ServerGUI extends JFrame {

	private int port;
	private ServerSocket serverSocket = null;

	private Thread acceptThread = null;
	// 이미지, 파일(효과음)은 포트+1 에서 ChatMsg 객체로 따로 받음
	private ServerSocket objServerSocket = null;
	private Thread objAcceptThread = null;
	private Vector<ClientHandler> users = new Vector<ClientHandler>();
	private Vector<Room> rooms = new Vector<Room>();
	private int roomCount = 0;

	private Vector<String> answers = new Vector<String>();
	private Vector<String> questions = new Vector<String>();
	private Vector<String> hints1 = new Vector<String>();
	private Vector<String> hints2 = new Vector<String>();
	private Vector<String> hints3 = new Vector<String>();
	private Random random = new Random();

	private Vector<String> logs = new Vector<String>();
	private boolean showChat = false;

	private JTextArea t_display;
	private JTextField t_roomFilter;
	private JButton b_filter, b_chat;
	private JButton b_connect, b_disconnect, b_exit;

	// 서버 창 생성
	public ServerGUI(int port) {
		super("초성 퀴즈 Server");

		buildGUI();

		setSize(500, 400);
		setLocation(500, 0);
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setVisible(true);

		this.port = port;

		loadWords();
	}

	// 화면 구성
	private void buildGUI() {
		add(createFilterPanel(), BorderLayout.NORTH);
		add(createDisplayPanel(), BorderLayout.CENTER);
		add(createControlPanel(), BorderLayout.SOUTH);
	}

	// 로그 필터 버튼 생성
	private JPanel createFilterPanel() {
		JPanel p = new JPanel(new GridLayout(1, 0));

		t_roomFilter = new JTextField();

		b_filter = new JButton("방 필터 적용");
		b_filter.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				refreshDisplay();
			}
		});

		t_roomFilter.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				refreshDisplay();
			}
		});

		b_chat = new JButton("채팅 보기");
		b_chat.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				showChat = !showChat;
				if (showChat) {
					b_chat.setText("채팅 숨기기");
				} else {
					b_chat.setText("채팅 보기");
				}
				refreshDisplay();
			}
		});

		p.add(new JLabel(" 방 번호(빈칸=전체)"));
		p.add(t_roomFilter);
		p.add(b_filter);
		p.add(b_chat);

		return p;
	}

	// 로그 출력창 생성
	private JPanel createDisplayPanel() {
		JPanel p = new JPanel(new BorderLayout());

		t_display = new JTextArea();
		t_display.setEditable(false);

		p.add(new JScrollPane(t_display), BorderLayout.CENTER);

		return p;
	}

	// 시작/종료 버튼 생성
	private JPanel createControlPanel() {
		JPanel p = new JPanel(new GridLayout(1, 0));

		b_connect = new JButton("서버 시작");
		b_connect.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				acceptThread = new Thread(new Runnable() {
					@Override
					public void run() {
						startServer();
					}
				});
				acceptThread.start();

				b_connect.setEnabled(false);
				b_disconnect.setEnabled(true);
				b_exit.setEnabled(false);
			}
		});

		b_disconnect = new JButton("서버 종료");
		b_disconnect.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				disconnect();

				b_connect.setEnabled(true);
				b_disconnect.setEnabled(false);
				b_exit.setEnabled(true);
			}
		});

		b_exit = new JButton("종료");
		b_exit.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				System.exit(0);
			}
		});

		p.add(b_connect);
		p.add(b_disconnect);
		p.add(b_exit);

		b_disconnect.setEnabled(false);

		return p;
	}

	// 서버 IP 확인
	private String getLocalAddr() {
		InetAddress local = null;
		String addr = "";
		try {
			local = InetAddress.getLocalHost();
			addr = local.getHostAddress();
		} catch (UnknownHostException e) {
			e.printStackTrace();
		}
		return addr;
	}

	// 접속 대기, 수락
	private void startServer() {
		Socket clientSocket = null;
		try {
			serverSocket = new ServerSocket(port);
			printDisplay("서버 시작: " + getLocalAddr() + " (포트 " + port + ")");

			objAcceptThread = new Thread(new Runnable() {
				@Override
				public void run() {
					startObjServer();
				}
			});
			objAcceptThread.start();

			while (acceptThread == Thread.currentThread()) {
				clientSocket = serverSocket.accept();

				String cAddr = clientSocket.getInetAddress().getHostAddress();
				printDisplay("클라이언트 접속: " + cAddr);

				ClientHandler cHandler = new ClientHandler(clientSocket);
				users.add(cHandler);
				cHandler.start();
			}
		} catch (SocketException e) {
			printDisplay("서버 소켓 종료");
		} catch (IOException e) {
			System.err.println("서버 소켓 오류> " + e.getMessage());
		}
	}

	// 이미지/파일 연결 받기 (포트+1)
	private void startObjServer() {
		Socket objSocket = null;
		try {
			objServerSocket = new ServerSocket(port + 1);
			printDisplay("이미지/파일 연결 대기 (포트 " + (port + 1) + ")");

			while (objAcceptThread == Thread.currentThread()) {
				objSocket = objServerSocket.accept();
				String oAddr = objSocket.getInetAddress().getHostAddress();
				ObjHandler oHandler = new ObjHandler(objSocket);
				oHandler.start();
			}
		} catch (SocketException e) {
			printDisplay("이미지/파일 소켓 종료");
		} catch (IOException e) {
			System.err.println("이미지/파일 소켓 오류> " + e.getMessage());
		}
	}

	// 서버 종료
	private void disconnect() {
		try {
			acceptThread = null;
			serverSocket.close();
			objAcceptThread = null;
			objServerSocket.close();

			Vector<ClientHandler> list = new Vector<ClientHandler>(users);
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				c.clientSocket.close();
				if (c.obj != null) {
					c.obj.objSocket.close();
				}
			}
		} catch (IOException e) {
			System.err.println("서버 소켓 닫기 오류> " + e.getMessage());
		}
	}

	// 로그 출력
	private void printDisplay(String msg) {
		// Date 문자열에서 시:분:초 부분만 잘라 씀
		String time = new Date().toString().substring(11, 19);
		final String line = "[" + time + "] " + msg;

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				logs.add(line);
				if (checkFilter(line)) {
					t_display.append(line + "\n");
					t_display.setCaretPosition(t_display.getDocument().getLength());
				}
			}
		});
	}

	// 채팅 로그 출력
	private void printChat(String msg) {
		printDisplay("[채팅] " + msg);
	}

	// 필터 조건 검사
	private boolean checkFilter(String line) {
		if (!showChat && line.contains("[채팅]")) {
			return false;
		}
		String roomNum = t_roomFilter.getText().trim();
		if (!roomNum.equals("") && !line.contains("[" + roomNum + "번 방]")) {
			return false;
		}
		return true;
	}

	// 필터 적용해서 다시 출력
	private void refreshDisplay() {
		t_display.setText("");
		for (int i = 0; i < logs.size(); i++) {
			String line = logs.get(i);
			if (checkFilter(line)) {
				t_display.append(line + "\n");
			}
		}
		t_display.setCaretPosition(t_display.getDocument().getLength());
	}

	// 문제 파일 읽기
	private void loadWords() {
		String fileName = "words.json";
		File file = new File(fileName);
		if (!file.exists()) {
			fileName = "src/words.json";
		}

		try {
			InputStream is;
			if (new File(fileName).exists()) {
				is = new FileInputStream(fileName);
			} else {
				// jar 로 실행하면 jar 안에 넣어둔 words.json 읽음
				is = ServerGUI.class.getResourceAsStream("/words.json");
			}
			if (is == null) {
				printDisplay("words.json 없음");
				return;
			}
			BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"));
			String line;
			while ((line = br.readLine()) != null) {
				if (line.contains("\"question\"")) {
					questions.add(getValue(line));
					hints1.add("");
					hints2.add("");
					hints3.add("");
				} else if (line.contains("\"answer\"")) {
					answers.add(getValue(line));
				} else if (line.contains("\"hint1\"")) {
					hints1.set(hints1.size() - 1, getValue(line));
				} else if (line.contains("\"hint2\"")) {
					hints2.set(hints2.size() - 1, getValue(line));
				} else if (line.contains("\"hint3\"")) {
					hints3.set(hints3.size() - 1, getValue(line));
				}
			}
			br.close();
			printDisplay("단어 " + answers.size() + "개 읽음");
		} catch (IOException e) {
			printDisplay("words.json 읽기 실패");
		}
	}

	// 효과음 파일을 바이트 배열로 읽기
	private byte[] loadSoundBytes(String fileName) {
		try {
			File file = new File("src/sounds/" + fileName);
			if (!file.exists()) {
				file = new File("sounds/" + fileName);
			}
			InputStream in = null;
			if (file.exists()) {
				in = new FileInputStream(file);
			} else {
				in = ServerGUI.class.getResourceAsStream("/sounds/" + fileName);
			}
			if (in == null) {
				return null;
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buf = new byte[4096];
			int nRead;
			while ((nRead = in.read(buf)) != -1) {
				out.write(buf, 0, nRead);
			}
			in.close();
			return out.toByteArray();
		} catch (IOException e) {
			System.err.println("효과음 읽기 오류> " + e.getMessage());
			return null;
		}
	}

	// 문제 데이터 값 추출
	private String getValue(String line) {
		String value = line.substring(line.indexOf(":") + 1).trim();
		if (value.endsWith(",")) {
			value = value.substring(0, value.length() - 1);
		}
		value = value.replace("\"", "");
		return value;
	}

	// 초성 추출
	private String getChosung(String word) {
		String cho = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ";
		String result = "";
		for (int i = 0; i < word.length(); i++) {
			char c = word.charAt(i);
			if (c >= '가' && c <= '힣') {
				int index = (c - '가') / 588;
				result = result + cho.charAt(index);
			} else {
				result = result + c;
			}
		}
		return result;
	}

	// 힌트 생성
	private String makeHint(String word, int count) {
		String hint = word.substring(0, count);
		hint = hint + getChosung(word.substring(count));
		return hint;
	}

	// 단계별 힌트 가져오기
	private String getHint(int index, int step) {
		String hint = "";
		if (step == 1) {
			hint = hints1.get(index);
		} else if (step == 2) {
			hint = hints2.get(index);
		} else {
			hint = hints3.get(index);
		}

		if (hint.equals("")) {
			String word = answers.get(index);
			int count = step;
			if (count > word.length() - 1) {
				count = word.length() - 1;
			}
			hint = makeHint(word, count);
		}
		return hint;
	}

	// 방 목록 메시지 생성
	private String getRoomList() {
		Vector<Room> list = new Vector<Room>(rooms);
		String result = "";
		for (int i = 0; i < list.size(); i++) {
			Room r = list.get(i);
			String state = "대기중";
			if (r.playing) {
				state = "게임중";
			}
			String lock = "공개";
			if (!r.password.equals("")) {
				lock = "비밀방";
			}
			if (i > 0) {
				result = result + ";";
			}
			result = result + r.id + "," + r.title + "," + r.members.size() + "/" + Protocol.MAX_USERS + "," + state + "," + lock + "," + r.mode;
		}
		return Protocol.RES_ROOM_LIST + "|" + result;
	}

	// 로비에 방 목록 전송
	private void sendRoomList() {
		String msg = getRoomList();
		Vector<ClientHandler> list = new Vector<ClientHandler>(users);
		for (int i = 0; i < list.size(); i++) {
			ClientHandler c = list.get(i);
			if (c.uid != null && c.room == null) {
				c.sendMessage(msg);
			}
		}
	}

	// 로비에 채팅 전송
	private void sendLobbyChat(String msg) {
		Vector<ClientHandler> list = new Vector<ClientHandler>(users);
		for (int i = 0; i < list.size(); i++) {
			ClientHandler c = list.get(i);
			if (c.uid != null && c.room == null) {
				c.sendMessage(msg);
			}
		}
	}

	// 새 방 번호 만들기
	private synchronized int nextRoomId() {
		roomCount++;
		return roomCount;
	}

	// 방 번호로 방 찾기
	private Room findRoom(int id) {
		Vector<Room> list = new Vector<Room>(rooms);
		for (int i = 0; i < list.size(); i++) {
			Room r = list.get(i);
			if (r.id == id) {
				return r;
			}
		}
		return null;
	}

	// 닉네임/방제목 검사
	private boolean checkName(String name) {
		if (name.equals("") || name.contains("|") || name.contains(";") || name.contains(",")) {
			return false;
		}
		return true;
	}

	private class Room {
		int id;
		String title;
		String password = "";
		String mode = Protocol.MODE_SOLO;
		int redScore = 0;
		int blueScore = 0;
		ClientHandler host;
		Vector<ClientHandler> members = new Vector<ClientHandler>();
		boolean playing = false;

		String answer = "";
		String chosung = "";
		boolean solved = false;
		// 지금 진행 중인 라운드 (아이템 사용 가능 여부 확인용)
		int nowRound = 0;

		Thread gameThread = null;

		// 방 생성
		Room(int id, String title, ClientHandler host) {
			this.id = id;
			this.title = title;
			this.host = host;
		}

		// 방 전체 전송
		void broadcasting(String msg) {
			Vector<ClientHandler> list = new Vector<ClientHandler>(members);
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				c.sendMessage(msg);
			}
		}

		// 본인 제외 전송
		void broadcastingOthers(String msg, ClientHandler me) {
			Vector<ClientHandler> list = new Vector<ClientHandler>(members);
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				if (c != me) {
					c.sendMessage(msg);
				}
			}
		}

		// 같은 팀에게만 전송
		void broadcastingTeam(String msg, String team) {
			Vector<ClientHandler> list = new Vector<ClientHandler>(members);
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				if (c.team.equals(team)) {
					c.sendMessage(msg);
				}
			}
		}

		// 효과음 파일 방 전체 전송
		void broadcastingSound(String fileName) {
			byte[] data = loadSoundBytes(fileName);
			if (data == null) {
				return;
			}
			ChatMsg msg = new ChatMsg("SERVER", ChatMsg.MODE_TX_FILE,
					Protocol.KIND_SOUND + "|" + id + "|" + fileName, null, data.length);
			Vector<ClientHandler> list = new Vector<ClientHandler>(members);
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				if (c.obj != null) {
					c.obj.sendFileData(msg, data);
				}
			}
		}

		// 팀 인원 세기
		int countTeam(String team) {
			Vector<ClientHandler> list = new Vector<ClientHandler>(members);
			int count = 0;
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				if (c.team.equals(team)) {
					count++;
				}
			}
			return count;
		}

		// 인원 적은 팀 고르기
		String pickTeam() {
			if (countTeam(Protocol.TEAM_RED) <= countTeam(Protocol.TEAM_BLUE)) {
				return Protocol.TEAM_RED;
			}
			return Protocol.TEAM_BLUE;
		}

		// 팀 바꾸기
		synchronized String changeTeam(ClientHandler c) {
			if (!mode.equals(Protocol.MODE_TEAM)) {
				return "팀전 방이 아님";
			}
			if (playing) {
				return "게임 중";
			}
			String other = Protocol.TEAM_RED;
			if (c.team.equals(Protocol.TEAM_RED)) {
				other = Protocol.TEAM_BLUE;
			}
			if (countTeam(other) >= Protocol.TEAM_MAX) {
				return "팀 정원 초과";
			}
			c.team = other;
			return "";
		}

		// 참가자 목록 생성
		String getUserList() {
			Vector<ClientHandler> list = new Vector<ClientHandler>(members);
			String result = "";
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				String state = "WAIT";
				if (c == host) {
					state = "HOST";
				} else if (c.ready) {
					state = "READY";
				}
				if (i > 0) {
					result = result + ";";
				}
				result = result + c.uid + "," + c.score + "," + state + "," + c.team;
			}
			return Protocol.USER_LIST + "|" + result;
		}

		// 방장 빼고 전원 준비 확인
		boolean checkReady() {
			Vector<ClientHandler> list = new Vector<ClientHandler>(members);
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				if (c != host && !c.ready) {
					return false;
				}
			}
			return true;
		}

		// 점수 순위 생성
		String getScoreList() {
			Vector<ClientHandler> list = new Vector<ClientHandler>(members);

			for (int i = 0; i < list.size() - 1; i++) {
				for (int j = i + 1; j < list.size(); j++) {
					if (list.get(j).score > list.get(i).score) {
						ClientHandler temp = list.get(i);
						list.set(i, list.get(j));
						list.set(j, temp);
					}
				}
			}

			String result = "";
			for (int i = 0; i < list.size(); i++) {
				if (i > 0) {
					result = result + ";";
				}
				result = result + list.get(i).uid + "," + list.get(i).score;
			}
			return result;
		}

		// 선착순 정답 판정
		synchronized void checkAnswer(ClientHandler c, String word) {
			printDisplay("[" + id + "번 방] " + c.uid + " 정답 제출: " + word);

			if (solved) {
				c.sendMessage(Protocol.ANSWER_WRONG + "|" + word + "|이미 정답 나옴");
				return;
			}

			String reason = "";
			if (!getChosung(word).equals(chosung)) {
				reason = "초성 불일치";
			} else if (!word.equals(answer)) {
				reason = "정답 아님";
			}

			if (!reason.equals("")) {
				c.sendMessage(Protocol.ANSWER_WRONG + "|" + word + "|" + reason);
				broadcastingOthers(Protocol.WRONG_BROADCAST + "|" + c.uid + "|" + word, c);
				printDisplay("[" + id + "번 방] 오답(" + reason + "): " + c.uid + " - " + word);
				broadcastingSound("wrong.wav");
				return;
			}

			solved = true;
			int point = Protocol.SCORE_CORRECT;
			if (c.doubleScore) {
				point = point * 2;
				c.doubleScore = false;
			}
			c.score = c.score + point;
			if (c.team.equals(Protocol.TEAM_RED)) {
				redScore = redScore + point;
			} else if (c.team.equals(Protocol.TEAM_BLUE)) {
				blueScore = blueScore + point;
			}

			broadcasting(Protocol.ROUND_END + "|" + c.uid + "|" + word + "|" + point);
			broadcasting(getUserList());
			broadcasting(Protocol.SCORE_SYNC + "|" + getScoreList());
			broadcastingSound("correct.wav");
			printDisplay("[" + id + "번 방] 정답: " + c.uid + " +" + point + "점 (" + getScoreList() + ")");
			// 팀 점수는 클라이언트가 개인 점수로 계산하니까 서버 로그에만 출력
			if (mode.equals(Protocol.MODE_TEAM)) {
				printDisplay("[" + id + "번 방] 팀 점수: RED " + redScore + " / BLUE " + blueScore);
			}
		}

		// 시간 초과 처리
		synchronized void timeOver() {
			if (solved) {
				return;
			}
			solved = true;
			broadcasting(Protocol.ROUND_END + "|-|" + answer + "|0");
			broadcastingSound("wrong.wav");
			printDisplay("[" + id + "번 방] 시간 초과, 정답: " + answer);
		}

		// 방 입장 처리
		synchronized String addUser(ClientHandler c, String pw) {
			if (!rooms.contains(this)) {
				return "없는 방";
			}
			if (playing) {
				return "게임 중";
			}
			if (members.size() >= Protocol.MAX_USERS) {
				return "정원 초과";
			}
			if (!password.equals("") && !password.equals(pw)) {
				return "비밀번호 불일치";
			}
			if (mode.equals(Protocol.MODE_TEAM)) {
				c.team = pickTeam();
			} else {
				c.team = Protocol.TEAM_NONE;
			}
			members.add(c);
			return "";
		}

		// 방 퇴장 처리
		synchronized void removeUser(ClientHandler c) {
			members.removeElement(c);
			printDisplay("[" + id + "번 방] " + c.uid + " 퇴장");

			if (members.size() == 0) {
				stop();
				rooms.removeElement(this);
				printDisplay("방 삭제: [" + id + "번 방] " + title);
			} else {
				if (host == c) {
					host = members.get(0);
					broadcasting(Protocol.HOST_CHANGE + "|" + host.uid);
					printDisplay("[" + id + "번 방] 방장 변경: " + host.uid);
				}
				broadcasting(getUserList());
			}
		}

		// 게임 진행 시작
		void start() {
			gameThread = new Thread(new Runnable() {
				@Override
				public void run() {
					Vector<Integer> used = new Vector<Integer>();

					for (int round = 1; round <= Protocol.TOTAL_ROUNDS; round++) {
						// 혼자 남으면 게임 끝냄
						if (gameThread != Thread.currentThread() || members.size() <= 1) {
							break;
						}

						int index = random.nextInt(answers.size());
						while (used.contains(index) && used.size() < answers.size()) {
							index = random.nextInt(answers.size());
						}
						used.add(index);

						answer = answers.get(index);
						chosung = getChosung(answer);
						solved = false;

						nowRound = round;
						broadcasting(Protocol.SHOW_QUIZ + "|" + round + "|" + chosung + "|" + questions.get(index));
						broadcastingSound("round_next.wav");
						printDisplay("[" + id + "번 방] " + round + "라운드 출제: " + answer + " (" + chosung + ")");
						applyItems();

						for (int sec = 1; sec <= Protocol.ROUND_SECONDS; sec++) {
							try {
								Thread.sleep(1000);
							} catch (InterruptedException e) {
								return;
							}

							if (solved || members.size() <= 1) {
								break;
							}

							broadcasting(Protocol.TIMER_TICK + "|" + (Protocol.ROUND_SECONDS - sec));

							if (sec == Protocol.HINT1_TIME) {
								broadcasting(Protocol.HINT_OPEN + "|1|" + getHint(index, 1));
							} else if (sec == Protocol.HINT2_TIME) {
								broadcasting(Protocol.HINT_OPEN + "|2|" + getHint(index, 2));
							} else if (sec == Protocol.HINT3_TIME) {
								broadcasting(Protocol.HINT_OPEN + "|3|" + getHint(index, 3));
							}
						}

						if (members.size() <= 1) {
							break;
						}

						timeOver();
						clearItems();

						try {
							Thread.sleep(Protocol.NEXT_ROUND_WAIT * 1000);
						} catch (InterruptedException e) {
							return;
						}
					}

					clearItems();
					nowRound = 0;
					playing = false;
					if (members.size() == 1) {
						printDisplay("[" + id + "번 방] 1명 남아서 게임 종료");
					}
					if (members.size() > 0) {
						if (mode.equals(Protocol.MODE_TEAM)) {
							String winner = Protocol.TEAM_DRAW;
							if (redScore > blueScore) {
								winner = Protocol.TEAM_RED;
							} else if (blueScore > redScore) {
								winner = Protocol.TEAM_BLUE;
							}
							broadcasting(Protocol.TEAM_RESULT + "|" + winner + "|" + redScore + "|" + blueScore);
							printDisplay("[" + id + "번 방] 팀전 결과: " + winner + " (RED " + redScore + " / BLUE " + blueScore + ")");
						}
						broadcasting(Protocol.GAME_OVER + "|" + getScoreList());
						broadcasting(getUserList());
						printDisplay("[" + id + "번 방] 게임 종료: " + getScoreList());
						sendRoomList();
					}
				}
			});
			gameThread.start();
		}

		// 지난 라운드에 쓴 아이템을 이번 라운드에 적용
		void applyItems() {
			Vector<ClientHandler> list = new Vector<ClientHandler>(members);
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				if (c.doubleNext == true) {
					c.doubleNext = false;
					c.doubleScore = true;
					printDisplay("[" + id + "번 방] " + c.uid + " 점수 2배 적용");
				}
				if (c.banNext == true) {
					c.banNext = false;
					c.banned = true;
					c.sendMessage(Protocol.INPUT_LOCK + "|" + Protocol.ROUND_SECONDS);
					printDisplay("[" + id + "번 방] " + c.uid + " 입력 금지 적용");
				}
			}
		}

		// 라운드 끝나면 이번 라운드 아이템 효과 풀기
		void clearItems() {
			Vector<ClientHandler> list = new Vector<ClientHandler>(members);
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				c.doubleScore = false;
				if (c.banned == true) {
					c.banned = false;
					c.sendMessage(Protocol.INPUT_UNLOCK);
				}
			}
		}

		// 게임 진행 중지
		void stop() {
			gameThread = null;
		}
	}

	private class ClientHandler extends Thread {
		private Socket clientSocket;
		private BufferedWriter out;
		private String uid;

		private Room room = null;
		private int score = 0;
		private boolean hasBanItem = false;
		private boolean hasDoubleItem = false;
		private boolean doubleScore = false;
		private boolean banned = false;
		// 다음 라운드에 걸릴 아이템
		private boolean doubleNext = false;
		private boolean banNext = false;
		private boolean ready = false;
		private String team = Protocol.TEAM_NONE;
		// 이 사람의 이미지/파일 연결
		private ObjHandler obj = null;

		// 클라이언트 처리 객체 생성
		public ClientHandler(Socket clientSocket) {
			this.clientSocket = clientSocket;
		}

		// 클라이언트 신호 수신/분기
		private void receiveMessages(Socket cs) {
			try {
				BufferedReader in = new BufferedReader(new InputStreamReader(cs.getInputStream(), "UTF-8"));
				out = new BufferedWriter(new OutputStreamWriter(cs.getOutputStream(), "UTF-8"));

				String message;
				while ((message = in.readLine()) != null) {
					String[] msg = message.split(Protocol.SEP);
					if (msg.length == 0) {
						sendMessage(Protocol.ERROR + "|알 수 없는 명령");
						continue;
					}

					if (msg[0].equals(Protocol.QUIT)) {
						break;
					}

					if (uid == null && !msg[0].equals(Protocol.SET_NAME)) {
						sendMessage(Protocol.ERROR + "|로그인 필요");
						continue;
					}

					if (msg[0].equals(Protocol.SET_NAME)) {
						setName(msg);
					} else if (msg[0].equals(Protocol.REQ_ROOM_LIST)) {
						sendMessage(getRoomList());
					} else if (msg[0].equals(Protocol.CREATE_ROOM)) {
						createRoom(msg);
					} else if (msg[0].equals(Protocol.ENTER_ROOM)) {
						enterRoom(msg);
					} else if (msg[0].equals(Protocol.LEAVE_ROOM)) {
						if (checkRoom(msg)) {
							sendMessage(Protocol.LEAVE_OK);
							leaveRoom();
						}
					} else if (msg[0].equals(Protocol.READY)) {
						if (checkRoom(msg)) {
							setReady();
						}
					} else if (msg[0].equals(Protocol.GAME_START)) {
						if (checkRoom(msg)) {
							gameStart();
						}
					} else if (msg[0].equals(Protocol.SUBMIT_ANSWER)) {
						if (checkRoom(msg)) {
							submitAnswer(msg);
						}
					} else if (msg[0].equals(Protocol.TYPING)) {
						if (checkRoom(msg)) {
							String text = "";
							if (msg.length >= 3) {
								text = msg[2];
							}
							room.broadcastingOthers(Protocol.TYPING_SHARE + "|" + uid + "|" + text, this);
						}
					} else if (msg[0].equals(Protocol.CHAT)) {
						if (msg.length < 3) {
							sendMessage(Protocol.ERROR + "|필드 부족");
						} else if (room == null && msg[1].equals(Protocol.LOBBY_ROOM_ID)) {
							sendLobbyChat(Protocol.CHAT + "|" + uid + "|" + msg[2]);
							printChat("[로비] " + uid + ": " + msg[2]);
						} else if (checkRoom(msg)) {
							room.broadcasting(Protocol.CHAT + "|" + uid + "|" + msg[2]);
							printChat("[" + room.id + "번 방] " + uid + ": " + msg[2]);
						}
					} else if (msg[0].equals(Protocol.USE_ITEM)) {
						if (checkRoom(msg)) {
							useItem(msg);
						}
					} else if (msg[0].equals(Protocol.EMOTICON)) {
						sendEmoticon(msg);
					} else if (msg[0].equals(Protocol.WHISPER)) {
						whisper(msg);
					} else if (msg[0].equals(Protocol.CHANGE_TEAM)) {
						if (checkRoom(msg)) {
							changeTeam();
						}
					} else if (msg[0].equals(Protocol.TEAM_CHAT)) {
						if (checkRoom(msg)) {
							teamChat(msg);
						}
					} else {
						sendMessage(Protocol.ERROR + "|알 수 없는 명령");
					}
				}
			} catch (IOException e) {
				System.err.println("서버 읽기 오류> " + e.getMessage());
			} finally {
				users.removeElement(this);
				if (room != null) {
					leaveRoom();
				}
				if (obj != null) {
					try {
						obj.objSocket.close();
					} catch (IOException e) {
						System.err.println("이미지/파일 소켓 닫기 오류> " + e.getMessage());
					}
				}
				if (uid == null) {
					printDisplay("접속 종료, 현재 참가자 수: " + users.size());
				} else {
					printDisplay(uid + " 퇴장, 현재 참가자 수: " + users.size());
				}

				try {
					cs.close();
				} catch (IOException e) {
					System.err.println("서버 닫기 오류> " + e.getMessage());
				}
			}
		}

		// 클라이언트에 신호 전달
		private synchronized void sendMessage(String msg) {
			try {
				out.write(msg + "\n");
				out.flush();
			} catch (IOException e) {
				System.err.println("서버 전송 오류> " + e.getMessage());
			}
		}

		// 전체 접속자 전송
		private void broadcasting(String msg) {
			Vector<ClientHandler> list = new Vector<ClientHandler>(users);
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				c.sendMessage(msg);
			}
		}

		// 방번호 확인
		private boolean checkRoom(String[] msg) {
			if (room == null || msg.length < 2 || !msg[1].equals(room.id + "")) {
				sendMessage(Protocol.ERROR + "|방번호 불일치");
				return false;
			}
			return true;
		}

		// 닉네임 설정
		private void setName(String[] msg) {
			if (uid != null) {
				sendMessage(Protocol.ERROR + "|이미 로그인됨");
				return;
			}
			if (msg.length < 2 || !checkName(msg[1])) {
				sendMessage(Protocol.NAME_NOT_OK + "|사용할 수 없는 닉네임");
				return;
			}
			Vector<ClientHandler> list = new Vector<ClientHandler>(users);
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				if (msg[1].equals(c.uid)) {
					sendMessage(Protocol.NAME_NOT_OK + "|이미 사용 중인 닉네임");
					printDisplay("닉네임 중복: " + msg[1]);
					return;
				}
			}

			uid = msg[1];
			sendMessage(Protocol.NAME_OK);
			printDisplay("새 참가자: " + uid);
			printDisplay("현재 참가자 수: " + users.size());
		}

		// 방 만들기
		private void createRoom(String[] msg) {
			if (room != null) {
				sendMessage(Protocol.ROOM_FAIL + "|이미 방에 있음");
				return;
			}
			if (msg.length < 2 || !checkName(msg[1])) {
				sendMessage(Protocol.ROOM_FAIL + "|사용할 수 없는 방제목");
				return;
			}

			String password = "";
			if (msg.length >= 3) {
				password = msg[2];
			}
			String mode = Protocol.MODE_SOLO;
			if (msg.length >= 4 && msg[3].equals(Protocol.MODE_TEAM)) {
				mode = Protocol.MODE_TEAM;
			}

			Room r = new Room(nextRoomId(), msg[1], this);
			r.password = password;
			r.mode = mode;
			if (mode.equals(Protocol.MODE_TEAM)) {
				team = Protocol.TEAM_RED;
			} else {
				team = Protocol.TEAM_NONE;
			}
			r.members.add(this);
			rooms.add(r);
			room = r;
			ready = false;

			sendMessage(Protocol.ROOM_OK + "|" + r.id + "|" + r.title + "|" + r.mode);
			r.broadcasting(r.getUserList());
			sendRoomList();

			String info = "방장: " + uid;
			if (!password.equals("")) {
				info = info + ", 비밀방";
			}
			if (mode.equals(Protocol.MODE_TEAM)) {
				info = info + ", 팀전";
			}
			printDisplay("방 생성: [" + r.id + "번 방] " + r.title + " (" + info + ")");
		}

		// 방 입장
		private void enterRoom(String[] msg) {
			if (room != null) {
				sendMessage(Protocol.ROOM_FAIL + "|이미 방에 있음");
				return;
			}

			Room r = null;
			try {
				r = findRoom(Integer.parseInt(msg[1]));
			} catch (NumberFormatException e) {
				System.err.println("방 번호 오류> " + msg[1]);
			}

			if (r == null) {
				sendMessage(Protocol.ROOM_FAIL + "|없는 방");
				return;
			}
			String pw = "";
			if (msg.length >= 3) {
				pw = msg[2];
			}
			String reason = r.addUser(this, pw);
			if (!reason.equals("")) {
				sendMessage(Protocol.ROOM_FAIL + "|" + reason);
				if (reason.equals("비밀번호 불일치")) {
					printDisplay("[" + r.id + "번 방] " + uid + " 비밀번호 불일치");
				}
				return;
			}

			room = r;
			ready = false;

			sendMessage(Protocol.ROOM_OK + "|" + r.id + "|" + r.title + "|" + r.mode);
			r.broadcasting(r.getUserList());
			sendRoomList();
			if (r.mode.equals(Protocol.MODE_TEAM)) {
				printDisplay("[" + r.id + "번 방] " + uid + " 입장 (" + team + "팀)");
			} else {
				printDisplay("[" + r.id + "번 방] " + uid + " 입장");
			}
		}

		// 방 나가기
		private void leaveRoom() {
			Room r = room;
			room = null;
			ready = false;
			r.removeUser(this);
			team = Protocol.TEAM_NONE;
			sendRoomList();
		}

		// 팀 바꾸기 요청
		private void changeTeam() {
			String reason = room.changeTeam(this);
			if (!reason.equals("")) {
				sendMessage(Protocol.ERROR + "|" + reason);
				return;
			}
			room.broadcasting(room.getUserList());
			printDisplay("[" + room.id + "번 방] " + uid + " 팀 변경: " + team);
		}

		// 팀 채팅 전달
		private void teamChat(String[] msg) {
			if (msg.length < 3) {
				sendMessage(Protocol.ERROR + "|필드 부족");
				return;
			}
			if (!room.mode.equals(Protocol.MODE_TEAM)) {
				sendMessage(Protocol.ERROR + "|팀전 방이 아님");
				return;
			}
			room.broadcastingTeam(Protocol.TEAM_CHAT + "|" + uid + "|" + msg[2], team);
			printChat("[" + room.id + "번 방] [" + team + "팀] " + uid + ": " + msg[2]);
		}

		// 귓속말 전달
		private void whisper(String[] msg) {
			if (msg.length < 3) {
				sendMessage(Protocol.WHISPER_FAIL + "|필드 부족");
				return;
			}
			if (msg[1].equals(uid)) {
				sendMessage(Protocol.WHISPER_FAIL + "|자기 자신에게 보낼 수 없음");
				return;
			}

			ClientHandler target = null;
			Vector<ClientHandler> list = new Vector<ClientHandler>(users);
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				if (msg[1].equals(c.uid)) {
					target = c;
				}
			}
			if (target == null) {
				sendMessage(Protocol.WHISPER_FAIL + "|대상 없음");
				return;
			}

			target.sendMessage(Protocol.WHISPER + "|" + uid + "|" + msg[2]);
			sendMessage(Protocol.WHISPER_OK + "|" + msg[1] + "|" + msg[2]);
			printChat("[귓속말] " + uid + " -> " + msg[1] + ": " + msg[2]);
		}

		// 이모티콘 전달 (EMOTICON|방번호|이모티콘ID -> EMOTICON|보낸사람|이모티콘ID)
		private void sendEmoticon(String[] msg) {
			if (msg.length < 3) {
				sendMessage(Protocol.ERROR + "|필드 부족");
			} else if (room == null && msg[1].equals(Protocol.LOBBY_ROOM_ID)) {
				sendLobbyChat(Protocol.EMOTICON + "|" + uid + "|" + msg[2]);
				printChat("[로비] " + uid + " 이모티콘: " + msg[2]);
			} else if (checkRoom(msg)) {
				room.broadcasting(Protocol.EMOTICON + "|" + uid + "|" + msg[2]);
				printChat("[" + room.id + "번 방] " + uid + " 이모티콘: " + msg[2]);
			}
		}

		// 이미지 전달 (사진) - 보낸 사람 포함 전체에게
		private void sendImage(ChatMsg cm) {
			// message: 종류|방번호|파일명
			String[] msg = cm.message.split(Protocol.SEP);
			if (msg.length < 3) {
				sendMessage(Protocol.ERROR + "|필드 부족");
				return;
			}
			cm.userID = uid;
			if (room == null && msg[1].equals(Protocol.LOBBY_ROOM_ID)) {
				Vector<ClientHandler> list = new Vector<ClientHandler>(users);
				for (int i = 0; i < list.size(); i++) {
					ClientHandler c = list.get(i);
					if (c.uid != null && c.room == null && c.obj != null) {
						c.obj.send(cm);
					}
				}
				printChat("[로비] " + uid + " 이미지: " + msg[2]);
			} else if (checkRoom(msg)) {
				Vector<ClientHandler> list = new Vector<ClientHandler>(room.members);
				for (int i = 0; i < list.size(); i++) {
					ClientHandler c = list.get(i);
					if (c.obj != null) {
						c.obj.send(cm);
					}
				}
				printChat("[" + room.id + "번 방] " + uid + " 이미지: " + msg[2]);
			}
		}

		// 파일 전달 (효과음) - 보낸 사람 빼고 전달
		private void sendFile(ChatMsg cm, byte[] data) {
			String[] msg = cm.message.split(Protocol.SEP);
			if (msg.length < 3) {
				sendMessage(Protocol.ERROR + "|필드 부족");
				return;
			}
			cm.userID = uid;
			if (room == null && msg[1].equals(Protocol.LOBBY_ROOM_ID)) {
				Vector<ClientHandler> list = new Vector<ClientHandler>(users);
				for (int i = 0; i < list.size(); i++) {
					ClientHandler c = list.get(i);
					if (c != this && c.uid != null && c.room == null && c.obj != null) {
						c.obj.sendFileData(cm, data);
					}
				}
				printChat("[로비] " + uid + " 파일: " + msg[2] + " (" + data.length + "바이트)");
			} else if (checkRoom(msg)) {
				Vector<ClientHandler> list = new Vector<ClientHandler>(room.members);
				for (int i = 0; i < list.size(); i++) {
					ClientHandler c = list.get(i);
					if (c != this && c.obj != null) {
						c.obj.sendFileData(cm, data);
					}
				}
				printChat("[" + room.id + "번 방] " + uid + " 파일: " + msg[2] + " (" + data.length + "바이트)");
			}
		}

		// 준비 상태 변경
		private void setReady() {
			if (room.playing) {
				sendMessage(Protocol.ERROR + "|게임 중");
				return;
			}
			if (room.host == this) {
				sendMessage(Protocol.ERROR + "|방장은 준비할 필요 없음");
				return;
			}

			ready = !ready;
			room.broadcasting(room.getUserList());
			if (ready) {
				printDisplay("[" + room.id + "번 방] " + uid + " 준비 완료");
			} else {
				printDisplay("[" + room.id + "번 방] " + uid + " 준비 취소");
			}
		}

		// 게임 시작
		private void gameStart() {
			if (room.host != this) {
				sendMessage(Protocol.START_FAIL + "|방장이 아님");
				return;
			}
			if (room.members.size() < Protocol.MIN_START_USERS) {
				sendMessage(Protocol.START_FAIL + "|인원 부족");
				return;
			}
			if (room.playing) {
				sendMessage(Protocol.START_FAIL + "|이미 게임 중");
				return;
			}
			if (answers.size() == 0) {
				sendMessage(Protocol.START_FAIL + "|단어 데이터 없음");
				return;
			}
			if (!room.checkReady()) {
				sendMessage(Protocol.START_FAIL + "|준비하지 않은 참가자 있음");
				return;
			}
			if (room.mode.equals(Protocol.MODE_TEAM)) {
				if (room.countTeam(Protocol.TEAM_RED) == 0 || room.countTeam(Protocol.TEAM_BLUE) == 0) {
					sendMessage(Protocol.START_FAIL + "|양 팀에 최소 1명씩 필요");
					return;
				}
			}

			Vector<ClientHandler> list = new Vector<ClientHandler>(room.members);
			for (int i = 0; i < list.size(); i++) {
				ClientHandler c = list.get(i);
				c.score = 0;
				c.hasBanItem = true;
				c.hasDoubleItem = true;
				c.doubleScore = false;
				c.banned = false;
				c.doubleNext = false;
				c.banNext = false;
				c.ready = false;
			}
			room.playing = true;
			room.redScore = 0;
			room.blueScore = 0;

			room.broadcasting(Protocol.START_OK);
			sendRoomList();
			printDisplay("[" + room.id + "번 방] 게임 시작");

			room.start();
		}

		// 정답 제출 처리
		private void submitAnswer(String[] msg) {
			if (msg.length < 3) {
				sendMessage(Protocol.ERROR + "|필드 부족");
				return;
			}
			if (!room.playing) {
				sendMessage(Protocol.ERROR + "|게임 중이 아님");
				return;
			}
			if (banned) {
				printDisplay("[" + room.id + "번 방] " + uid + " 입력 금지 중 제출 무시: " + msg[2]);
				return;
			}

			room.checkAnswer(this, msg[2].trim());
		}

		// 아이템 사용
		private void useItem(String[] msg) {
			if (msg.length < 3) {
				sendMessage(Protocol.ERROR + "|필드 부족");
				return;
			}
			if (!room.playing) {
				sendMessage(Protocol.ITEM_FAIL + "|게임 중이 아님");
				return;
			}
			// 아이템은 다음 라운드에 걸리니까 마지막 라운드에는 못 씀
			if (room.nowRound >= Protocol.TOTAL_ROUNDS) {
				sendMessage(Protocol.ITEM_FAIL + "|마지막 라운드에는 사용 불가");
				return;
			}

			if (msg[2].equals(Protocol.ITEM_DOUBLE_SCORE)) {
				if (!hasDoubleItem) {
					sendMessage(Protocol.ITEM_FAIL + "|보유 아이템 없음");
					return;
				}
				hasDoubleItem = false;
				doubleNext = true;
				room.broadcasting(Protocol.ITEM_APPLIED + "|" + uid + "|" + msg[2] + "|" + uid);
				room.broadcasting(Protocol.CHAT + "|" + uid + "|점수2배 아이템 사용 (다음 라운드 적용)");
				printDisplay("[" + room.id + "번 방] 아이템: " + uid + " 점수 2배 (다음 라운드)");

			} else if (msg[2].equals(Protocol.ITEM_BAN_INPUT)) {
				if (!hasBanItem) {
					sendMessage(Protocol.ITEM_FAIL + "|보유 아이템 없음");
					return;
				}

				ClientHandler target = null;
				if (msg.length >= 4) {
					Vector<ClientHandler> list = new Vector<ClientHandler>(room.members);
					for (int i = 0; i < list.size(); i++) {
						ClientHandler c = list.get(i);
						if (c.uid.equals(msg[3])) {
							target = c;
						}
					}
				}
				if (target == null || target == this) {
					sendMessage(Protocol.ITEM_FAIL + "|잘못된 대상");
					return;
				}

				hasBanItem = false;
				target.banNext = true;
				room.broadcasting(Protocol.ITEM_APPLIED + "|" + uid + "|" + msg[2] + "|" + target.uid);
				room.broadcasting(Protocol.CHAT + "|" + uid + "|" + target.uid + " 입력금지 아이템 사용 (다음 라운드 적용)");
				printDisplay("[" + room.id + "번 방] 아이템: " + uid + " -> " + target.uid + " 입력 금지 (다음 라운드)");

			} else {
				sendMessage(Protocol.ITEM_FAIL + "|없는 아이템");
			}
		}

		// 수신 스레드 실행
		@Override
		public void run() {
			receiveMessages(clientSocket);
		}
	}

	// 서버 실행
	// 이미지/파일 연결 하나 처리 (ChatMsg 객체 스트림)
	private class ObjHandler extends Thread {
		private Socket objSocket;
		private ObjectOutputStream out;
		private BufferedOutputStream bos;
		private BufferedInputStream bis;
		private ClientHandler owner = null;

		// 연결 객체 생성
		public ObjHandler(Socket objSocket) {
			this.objSocket = objSocket;
		}

		// ChatMsg 수신/분기
		private void receiveMessages(Socket cs) {
			try {
				bos = new BufferedOutputStream(cs.getOutputStream());
				out = new ObjectOutputStream(bos);
				out.flush();
				bis = new BufferedInputStream(cs.getInputStream());
				ObjectInputStream in = new ObjectInputStream(bis);

				ChatMsg cm;
				while ((cm = (ChatMsg) in.readObject()) != null) {
					if (cm.mode == ChatMsg.MODE_LOGIN) {
						// 같은 닉네임으로 로그인한 사람한테 연결해줌
						Vector<ClientHandler> list = new Vector<ClientHandler>(users);
						for (int i = 0; i < list.size(); i++) {
							ClientHandler c = list.get(i);
							if (c.uid != null && c.uid.equals(cm.userID) && c.obj == null) {
								owner = c;
								c.obj = this;
							}
						}
						if (owner == null) {
							printDisplay("이미지/파일 연결 거부: " + cm.userID);
							break;
						}
						printDisplay(owner.uid + " 이미지/파일 연결됨");
					} else if (cm.mode == ChatMsg.MODE_LOGOUT) {
						break;
					} else if (cm.mode == ChatMsg.MODE_TX_IMAGE) {
						if (owner != null) {
							owner.sendImage(cm);
						}
					} else if (cm.mode == ChatMsg.MODE_TX_FILE) {
						// 파일 크기만큼 내용 받기 (다 읽어야 다음 메시지가 안 꼬임)
						byte[] data = new byte[(int) cm.size];
						int total = 0;
						while (total < data.length) {
							int nRead = bis.read(data, total, data.length - total);
							if (nRead == -1) {
								break;
							}
							total = total + nRead;
						}
						if (total < data.length) {
							printDisplay("파일 받는 중 끊김: " + cm.message + " (" + total + "/" + data.length + ")");
							break;
						}
						if (owner != null) {
							owner.sendFile(cm, data);
						}
					}
				}
			} catch (IOException e) {
				System.err.println("이미지/파일 읽기 오류> " + e.getMessage());
			} catch (ClassNotFoundException e) {
				System.err.println("이미지/파일 객체 오류> " + e.getMessage());
			} finally {
				if (owner != null && owner.obj == this) {
					owner.obj = null;
				}
				try {
					cs.close();
				} catch (IOException e) {
					System.err.println("이미지/파일 닫기 오류> " + e.getMessage());
				}
			}
		}

		// ChatMsg 객체 전송
		private synchronized void send(ChatMsg msg) {
			try {
				out.writeObject(msg);
				out.flush();
			} catch (IOException e) {
				System.err.println("이미지/파일 전송 오류> " + e.getMessage());
			}
		}

		// 파일 모드 메시지 보내고 바로 파일 내용 이어서 보냄
		private synchronized void sendFileData(ChatMsg msg, byte[] data) {
			send(msg);
			try {
				bos.write(data, 0, data.length);
				bos.flush();
			} catch (IOException e) {
				System.err.println("이미지/파일 전송 오류> " + e.getMessage());
			}
		}

		@Override
		public void run() {
			receiveMessages(objSocket);
		}
	}

	public static void main(String[] args) {
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				int port = Protocol.PORT;

				ServerGUI server = new ServerGUI(port);
			}
		});
	}
}
