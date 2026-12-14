import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.io.File;
import java.io.InputStream;

public class ClientGUI extends JFrame {

    // ===============================
    //  서버 연결 정보 및 화면 컴포넌트로 사용하는 것들
    // ===============================

    public static final String SCREEN_LOGIN = "LOGIN";
    public static final String SCREEN_LOBBY = "LOBBY";
    public static final String SCREEN_ROOM = "ROOM";

    private static final String SERVER_IP = "127.0.0.1";
    private static final int SERVER_PORT = 54321;
    private static final String LOBBY_ROOM_ID = "0";

    private CardLayout cardLayout;
    private JPanel mainContainer;
    private String myNickname = "";

    private ClientSocket clientSocket;
    private boolean isConnected = false;

    // 현재 들어와있는 방 정보 기억해두기
    private String currentRoomId = "";
    private String currentRoomTitle = "";
    private String currentRoomMode = Protocol.MODE_SOLO;
    private String pendingRoomMode = Protocol.MODE_SOLO;
    private String currentHost = "";
    private String myTeam = Protocol.TEAM_NONE;
    private boolean isGamePlaying = false;
    private boolean isRoundActive = false;
    private boolean isReady = false;
    private boolean isInputLocked = false;
    private boolean isTeamChatMode = false;
    private String lastSentTyping = "";
    private String serverTeamWinner = "";
    private String serverRedScore = "";
    private String serverBlueScore = "";
    private int currentRound = 0;
    private Timer nextRoundTimer;
    private int nextRoundWaitSec = 0;

    // 대기실 컴포넌트
    private JLabel lobbyUserLabel;
    private DefaultTableModel roomTableModel;
    private JTable roomTable;
    private JTextPane lobbyChatPane;
    private JTextField lobbyChatInput;

    // 게임방 화면 컴포넌트
    private JLabel roomInfoLabel;
    private JLabel teamScoreLabel;
    private JLabel roundLabel;
    private JLabel timerLabel;
    private JButton changeTeamBtn;
    private JButton startBtn;
    private JLabel quizQuestionLabel;
    private JLabel chosungLabel;
    private JLabel hintLabel;
    private JLabel inputModeLabel;
    private JButton chatScopeBtn;
    private JTextField roomInputField;
    private JButton roomEmoticonBtn;

    // 사진, 효과음 파일은 따로 연결한 ObjSocket 으로 주고받음 (포트+1, ChatMsg 객체)
    private ObjSocket objSocket;
    private String serverIp = SERVER_IP;
    private int serverPort = SERVER_PORT;
    private static final String[] SOUND_IDS = {"ding", "clap", "boo"};
    private static final String[] SOUND_NAMES = {"딩동", "박수", "우우"};
    private JButton banItemBtn;
    private JButton doubleItemBtn;
    private UserCard[] userCards = new UserCard[4];

    // ===============================
    //  프레임, 소켓 연결 준비
    // ===============================
    public ClientGUI() {
        clientSocket = new ClientSocket(this, SERVER_IP, SERVER_PORT);
        objSocket = new ObjSocket(this, SERVER_IP, SERVER_PORT + 1);

        setTitle("초성 퀴즈 온라인 - ClientGUI");
        setSize(800, 650);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (isConnected) {
                    clientSocket.sendMessage(Protocol.QUIT);
                }
                objSocket.disconnect();
                clientSocket.disconnect();
            }
        });

        cardLayout = new CardLayout();
        mainContainer = new JPanel(cardLayout);

        add(mainContainer);

        mainContainer.add(createLoginPanel(), SCREEN_LOGIN);
        mainContainer.add(createLobbyPanel(), SCREEN_LOBBY);
        mainContainer.add(createRoomPanel(), SCREEN_ROOM);

        showScreen(SCREEN_LOGIN);

        setVisible(true);
    }

    // ===============================
    // 로그인
    // ===============================
    private JPanel createLoginPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(220, 220, 220));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.gridx = 0;

        // 타이틀 초성퀴즈
        JLabel titleLabel = new JLabel("초성 퀴즈", SwingConstants.CENTER);
        titleLabel.setFont(new Font("맑은 고딕", Font.BOLD, 48));
        gbc.gridy = 0;
        gbc.insets = new Insets(20, 10, 60, 10);
        panel.add(titleLabel, gbc);

        // 닉네임 입력 행
        JPanel inputPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 0));
        inputPanel.setOpaque(false);

        JLabel nicknameLabel = new JLabel("닉네임");
        nicknameLabel.setFont(new Font("맑은 고딕", Font.PLAIN, 15));

        JTextField nicknameField = new JTextField(20);
        nicknameField.setPreferredSize(new Dimension(220, 30));
        nicknameField.setFont(new Font("맑은 고딕", Font.PLAIN, 14));

        inputPanel.add(nicknameLabel);
        inputPanel.add(nicknameField);

        // 서버 주소, 포트 입력 (처음 값은 기본값)
        JLabel ipLabel = new JLabel("서버 IP");
        ipLabel.setFont(new Font("맑은 고딕", Font.PLAIN, 15));
        JTextField ipField = new JTextField(serverIp, 12);
        ipField.setPreferredSize(new Dimension(140, 30));
        ipField.setFont(new Font("맑은 고딕", Font.PLAIN, 14));
        JLabel portLabel = new JLabel("포트");
        portLabel.setFont(new Font("맑은 고딕", Font.PLAIN, 15));
        JTextField portField = new JTextField(serverPort + "", 5);
        portField.setPreferredSize(new Dimension(60, 30));
        portField.setFont(new Font("맑은 고딕", Font.PLAIN, 14));
        inputPanel.add(ipLabel);
        inputPanel.add(ipField);
        inputPanel.add(portLabel);
        inputPanel.add(portField);

        // 주소를 고치면 그 주소로 접속하게 소켓을 다시 만듦
        DocumentListener addrListener = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                setServerAddress(ipField.getText(), portField.getText());
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                setServerAddress(ipField.getText(), portField.getText());
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        };
        ipField.getDocument().addDocumentListener(addrListener);
        portField.getDocument().addDocumentListener(addrListener);

        gbc.gridy = 1;
        gbc.insets = new Insets(10, 10, 25, 10);
        panel.add(inputPanel, gbc);

        // 접속/나가기 버튼
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 0));
        buttonPanel.setOpaque(false);

        JButton loginBtn = new JButton("접속");
        JButton exitBtn = new JButton("나가기");

        loginBtn.setPreferredSize(new Dimension(80, 32));
        exitBtn.setPreferredSize(new Dimension(80, 32));

        loginBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String nickname = nicknameField.getText().trim();

                if (nickname.isEmpty()) {
                    JOptionPane.showMessageDialog(ClientGUI.this, "닉네임을 입력해주세요.");
                    return;
                }
                if (Protocol.hasReservedDelims(nickname)) {
                    JOptionPane.showMessageDialog(ClientGUI.this, "닉네임에 |, ;, , 문자는 사용할 수 없습니다.");
                    return;
                }

                if (!isConnected) {
                    isConnected = clientSocket.connect();
                    if (!isConnected) {
                        JOptionPane.showMessageDialog(ClientGUI.this, "서버에 연결할 수 없습니다.");
                        return;
                    }
                }

                myNickname = nickname;
                clientSocket.sendMessage(Protocol.build(Protocol.SET_NAME, nickname));
            }
        });

        // 엔터 키 입력 로그인되도록
        nicknameField.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                loginBtn.doClick();
            }
        });

        // 서버 IP 칸에서 엔터 쳐도 접속
        ipField.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                loginBtn.doClick();
            }
        });

        exitBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                System.exit(0);
            }
        });

        buttonPanel.add(loginBtn);
        buttonPanel.add(exitBtn);

        gbc.gridy = 2;
        gbc.insets = new Insets(0, 10, 30, 10);
        panel.add(buttonPanel, gbc);

        return panel;
    }

    // ===============================
    // 대기실 화면 (방 목록 / 방 만들기 / 채팅) 기능 있음
    // ===============================
    private JPanel createLobbyPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));
        panel.setBackground(new Color(230, 230, 230));

        //  새로고침, 방 만들기 버튼
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.setOpaque(false);

        lobbyUserLabel = new JLabel("로비");
        lobbyUserLabel.setFont(new Font("맑은 고딕", Font.BOLD, 15));

        JPanel topButtonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        topButtonPanel.setOpaque(false);

        JButton refreshBtn = new JButton("새로고침");
        JButton createRoomBtn = new JButton("방 만들기");

        topButtonPanel.add(refreshBtn);
        topButtonPanel.add(createRoomBtn);

        topPanel.add(lobbyUserLabel, BorderLayout.WEST);
        topPanel.add(topButtonPanel, BorderLayout.EAST);

        panel.add(topPanel, BorderLayout.NORTH);

        // 방목록 + 채팅창 들어갈 영역
        JPanel centerContainer = new JPanel();
        centerContainer.setLayout(new BoxLayout(centerContainer, BoxLayout.Y_AXIS));
        centerContainer.setOpaque(false);

        // 방 목록
        JPanel roomSectionPanel = new JPanel(new BorderLayout(0, 5));
        roomSectionPanel.setOpaque(false);

        JLabel roomListTitle = new JLabel("방 목록");
        roomListTitle.setFont(new Font("맑은 고딕", Font.BOLD, 13));
        roomSectionPanel.add(roomListTitle, BorderLayout.NORTH);

        String[] columnNames = {"방 번호", "제목", "인원", "상태", "공개", "모드"};
        roomTableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        roomTable = new JTable(roomTableModel);
        roomTable.setRowHeight(26);
        roomTable.setFont(new Font("맑은 고딕", Font.PLAIN, 12));
        roomTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        roomTable.getTableHeader().setReorderingAllowed(false);

        // 가운데 정렬
        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        roomTable.getColumnModel().getColumn(0).setPreferredWidth(65);
        roomTable.getColumnModel().getColumn(0).setCellRenderer(centerRenderer);
        roomTable.getColumnModel().getColumn(1).setPreferredWidth(295);
        roomTable.getColumnModel().getColumn(2).setPreferredWidth(70);
        roomTable.getColumnModel().getColumn(2).setCellRenderer(centerRenderer);
        roomTable.getColumnModel().getColumn(3).setPreferredWidth(75);
        roomTable.getColumnModel().getColumn(3).setCellRenderer(centerRenderer);
        roomTable.getColumnModel().getColumn(4).setPreferredWidth(65);
        roomTable.getColumnModel().getColumn(4).setCellRenderer(centerRenderer);
        roomTable.getColumnModel().getColumn(5).setPreferredWidth(65);
        roomTable.getColumnModel().getColumn(5).setCellRenderer(centerRenderer);

        JScrollPane tableScrollPane = new JScrollPane(roomTable);
        tableScrollPane.setPreferredSize(new Dimension(740, 220));
        roomSectionPanel.add(tableScrollPane, BorderLayout.CENTER);

        centerContainer.add(roomSectionPanel);
        centerContainer.add(Box.createVerticalStrut(15));

        // 채팅창 (이미지 이모티콘 및 귓속말 색상 출력을 위해 JTextPane 사용)
        JPanel chatSectionPanel = new JPanel(new BorderLayout(0, 5));
        chatSectionPanel.setOpaque(false);

        JLabel chatTitle = new JLabel("채팅 (/w 닉네임 내용 으로 귓속말 가능)");
        chatTitle.setFont(new Font("맑은 고딕", Font.BOLD, 13));
        chatSectionPanel.add(chatTitle, BorderLayout.NORTH);

        lobbyChatPane = new JTextPane();
        lobbyChatPane.setEditable(false);
        lobbyChatPane.setFont(new Font("맑은 고딕", Font.PLAIN, 12));

        JScrollPane chatScrollPane = new JScrollPane(lobbyChatPane);
        chatScrollPane.setPreferredSize(new Dimension(740, 145));
        chatSectionPanel.add(chatScrollPane, BorderLayout.CENTER);

        JPanel lobbyInputRow = new JPanel(new BorderLayout(6, 0));
        lobbyInputRow.setOpaque(false);

        lobbyChatInput = new JTextField();
        lobbyChatInput.setFont(new Font("맑은 고딕", Font.PLAIN, 12));
        lobbyChatInput.setPreferredSize(new Dimension(0, 28));

        JButton lobbyEmoticonBtn = new JButton("이모티콘");
        lobbyEmoticonBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showEmoticonPopup(lobbyEmoticonBtn, LOBBY_ROOM_ID);
            }
        });

        lobbyInputRow.add(lobbyChatInput, BorderLayout.CENTER);
        lobbyInputRow.add(lobbyEmoticonBtn, BorderLayout.EAST);

        // 사진, 효과음 보내기 버튼 (실제 파일 데이터를 보냄)
        JButton lobbySendBtn = new JButton("사진/효과음");
        lobbySendBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showSendMenu(LOBBY_ROOM_ID);
            }
        });
        lobbyInputRow.add(lobbySendBtn, BorderLayout.WEST);

        chatSectionPanel.add(lobbyInputRow, BorderLayout.SOUTH);

        centerContainer.add(chatSectionPanel);

        panel.add(centerContainer, BorderLayout.CENTER);

        // ===============================
        // 대기실에서 사용하는 액션 모음
        // 채팅 전송 / 새로고침 / 방 입장 / 방 만들기
        // ===============================

        // 로비에서 채팅 입력하면 귓속말(/w) 또는 일반 로비 채팅(CHAT|0|내용) 전송
        lobbyChatInput.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String message = lobbyChatInput.getText().trim();
                if (message.isEmpty()) {
                    return;
                }
                if (message.startsWith("/w ")) {
                    if (trySendWhisper(message)) {
                        lobbyChatInput.setText("");
                    }
                    return;
                }
                if (Protocol.hasReservedDelims(message)) {
                    JOptionPane.showMessageDialog(ClientGUI.this, "채팅에 |, ;, , 문자는 사용할 수 없습니다.");
                    return;
                }
                clientSocket.sendMessage(Protocol.build(Protocol.CHAT, LOBBY_ROOM_ID, message));
                lobbyChatInput.setText("");
            }
        });

        // 새로고침 버튼 누르면 방 목록 요청 전송 (REQ_ROOM_LIST)
        refreshBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                clientSocket.sendMessage(Protocol.REQ_ROOM_LIST);
            }
        });

        // 방 목록 더블 클릭 하면 방 입장 요청 전송 (ENTER_ROOM|방번호(|비밀번호))
        roomTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int selectedRow = roomTable.getSelectedRow();
                    if (selectedRow != -1) {
                        String roomId = String.valueOf(roomTableModel.getValueAt(selectedRow, 0));
                        String lockState = String.valueOf(roomTableModel.getValueAt(selectedRow, 4));
                        String modeLabel = String.valueOf(roomTableModel.getValueAt(selectedRow, 5));
                        pendingRoomMode = "팀전".equals(modeLabel) ? Protocol.MODE_TEAM : Protocol.MODE_SOLO;

                        if ("비밀방".equals(lockState)) {
                            String password = JOptionPane.showInputDialog(ClientGUI.this, "비밀번호를 입력하세요.");
                            if (password == null) {
                                return; // 취소 버튼
                            }
                            clientSocket.sendMessage(Protocol.build(Protocol.ENTER_ROOM, roomId, password.trim()));
                        } else {
                            clientSocket.sendMessage(Protocol.build(Protocol.ENTER_ROOM, roomId));
                        }
                    }
                }
            }
        });

        // 방 만들기 버튼 누르면 방 생성 모달 열기
        createRoomBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openCreateRoomDialog();
            }
        });

        return panel;
    }

    // ===============================
    // 방 만들기 모달 창 (방 제목 + 비밀번호 + 개인전/팀전 모드 선택)
    // ===============================
    private void openCreateRoomDialog() {
        JDialog dialog = new JDialog(this, "방 만들기", true);
        dialog.setSize(380, 250);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new GridBagLayout());
        dialog.getContentPane().setBackground(new Color(220, 220, 220));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 10, 8, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel titleLabel = new JLabel("방 제목");
        JTextField titleField = new JTextField(15);

        gbc.gridx = 0; gbc.gridy = 0;
        dialog.add(titleLabel, gbc);
        gbc.gridx = 1; gbc.gridy = 0;
        dialog.add(titleField, gbc);

        JLabel pwLabel = new JLabel("비밀번호(선택)");
        JPasswordField pwField = new JPasswordField(15);

        gbc.gridx = 0; gbc.gridy = 1;
        dialog.add(pwLabel, gbc);
        gbc.gridx = 1; gbc.gridy = 1;
        dialog.add(pwField, gbc);

        JLabel modeLabel = new JLabel("게임 모드");
        JPanel modePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        modePanel.setOpaque(false);
        JRadioButton soloRadio = new JRadioButton("개인전", true);
        JRadioButton teamRadio = new JRadioButton("팀전 (2:2)");
        soloRadio.setOpaque(false);
        teamRadio.setOpaque(false);
        ButtonGroup modeGroup = new ButtonGroup();
        modeGroup.add(soloRadio);
        modeGroup.add(teamRadio);
        modePanel.add(soloRadio);
        modePanel.add(teamRadio);

        gbc.gridx = 0; gbc.gridy = 2;
        dialog.add(modeLabel, gbc);
        gbc.gridx = 1; gbc.gridy = 2;
        dialog.add(modePanel, gbc);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 0));
        btnPanel.setOpaque(false);
        JButton createBtn = new JButton("생성");
        JButton cancelBtn = new JButton("취소");

        createBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String roomTitle = titleField.getText().trim();
                String password = new String(pwField.getPassword()).trim();
                String mode = teamRadio.isSelected() ? Protocol.MODE_TEAM : Protocol.MODE_SOLO;

                if (roomTitle.isEmpty()) {
                    JOptionPane.showMessageDialog(dialog, "방 제목을 입력해주세요.");
                    return;
                }
                if (Protocol.hasReservedDelims(roomTitle)) {
                    JOptionPane.showMessageDialog(dialog, "방 제목에 구분자(|, ;, ,)를 사용할 수 없습니다.");
                    return;
                }
                if (Protocol.hasReservedDelims(password)) {
                    JOptionPane.showMessageDialog(dialog, "비밀번호에 구분자(|, ;, ,)를 사용할 수 없습니다.");
                    return;
                }
                pendingRoomMode = mode;
                dialog.dispose();
                // 4번째 필드에 모드를 담아 전송 (비밀번호 미입력 시 빈 문자열)
                clientSocket.sendMessage(Protocol.build(Protocol.CREATE_ROOM, roomTitle, password, mode));
            }
        });

        // 방 제목이나 비밀번호 입력 후 엔터 치면 바로 생성되도록
        ActionListener submitOnEnter = new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                createBtn.doClick();
            }
        };
        titleField.addActionListener(submitOnEnter);
        pwField.addActionListener(submitOnEnter);

        cancelBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dialog.dispose();
            }
        });

        btnPanel.add(createBtn);
        btnPanel.add(cancelBtn);

        gbc.gridx = 0; gbc.gridy = 3;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(10, 10, 10, 10);
        dialog.add(btnPanel, gbc);

        dialog.setVisible(true);
    }

    // ===============================
    // 게임방 화면 (시안 + 힌트창 + 말풍선 유저카드)
    // ===============================
    private JPanel createRoomPanel() {

        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 16, 16, 16));
        panel.setBackground(new Color(220, 220, 220));

        // 1. 위쪽 흰색 박스 (방 정보 + 버튼 + 문제 박스)
        JPanel topWhiteBox = new JPanel(new BorderLayout(0, 10));
        topWhiteBox.setBackground(Color.WHITE);
        topWhiteBox.setBorder(BorderFactory.createEmptyBorder(12, 15, 16, 15));

        // 상단 헤더 (방제목, 팀 점수, 라운드/타이머, 팀변경/시작/나가기 버튼)
        JPanel headerPanel = new JPanel(new BorderLayout(10, 0));
        headerPanel.setOpaque(false);

        JPanel leftHeaderPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        leftHeaderPanel.setOpaque(false);

        roomInfoLabel = new JLabel("[1] 게임방");
        roomInfoLabel.setFont(new Font("맑은 고딕", Font.BOLD, 14));

        teamScoreLabel = new JLabel("RED 0 : 0 BLUE");
        teamScoreLabel.setFont(new Font("맑은 고딕", Font.BOLD, 13));
        teamScoreLabel.setForeground(new Color(80, 60, 160));
        teamScoreLabel.setVisible(false);

        leftHeaderPanel.add(roomInfoLabel);
        leftHeaderPanel.add(teamScoreLabel);

        JPanel rightControlPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightControlPanel.setOpaque(false);

        roundLabel = new JLabel("대기중");
        roundLabel.setFont(new Font("맑은 고딕", Font.BOLD, 13));

        timerLabel = new JLabel("0초");
        timerLabel.setFont(new Font("맑은 고딕", Font.BOLD, 13));
        timerLabel.setForeground(new Color(200, 60, 60));

        changeTeamBtn = new JButton("팀 변경");
        changeTeamBtn.setVisible(false);
        startBtn = new JButton("게임 시작");
        JButton leaveBtn = new JButton("방 나가기");

        startBtn.setEnabled(false);

        rightControlPanel.add(roundLabel);
        rightControlPanel.add(timerLabel);
        rightControlPanel.add(changeTeamBtn);
        // 사진, 효과음 보내기 버튼
        JButton roomSendBtn = new JButton("보내기");
        roomSendBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!currentRoomId.isEmpty()) {
                    showSendMenu(currentRoomId);
                }
            }
        });
        rightControlPanel.add(roomSendBtn);
        rightControlPanel.add(startBtn);
        rightControlPanel.add(leaveBtn);

        headerPanel.add(leftHeaderPanel, BorderLayout.WEST);
        headerPanel.add(rightControlPanel, BorderLayout.EAST);

        // 가운데 문제 박스 (시안처럼 네모 테두리)
        JPanel quizWrapper = new JPanel(new GridBagLayout());
        quizWrapper.setOpaque(false);

        JPanel quizBox = new JPanel();
        quizBox.setLayout(new BoxLayout(quizBox, BoxLayout.Y_AXIS));
        quizBox.setBackground(Color.WHITE);
        quizBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.BLACK, 1),
                BorderFactory.createEmptyBorder(14, 20, 14, 20)
        ));
        quizBox.setPreferredSize(new Dimension(620, 235));
        // 문제 설명(사전 뜻풀이)이 길어서 3줄까지 보이게 높이를 늘림
        quizBox.setPreferredSize(new Dimension(620, 280));

        quizQuestionLabel = new JLabel("방장이 게임을 시작할 때까지 기다려주세요.", SwingConstants.CENTER);
        quizQuestionLabel.setFont(new Font("맑은 고딕", Font.BOLD, 15));
        quizQuestionLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        quizQuestionLabel.setPreferredSize(new Dimension(560, 64));
        quizQuestionLabel.setMaximumSize(new Dimension(560, 64));

        chosungLabel = new JLabel("ㅅ ㅅ ㅊ ㅂ", SwingConstants.CENTER);
        chosungLabel.setFont(new Font("맑은 고딕", Font.BOLD, 28));
        chosungLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        chosungLabel.setMaximumSize(new Dimension(480, 56));
        chosungLabel.setPreferredSize(new Dimension(480, 56));
        chosungLabel.setBorder(BorderFactory.createLineBorder(Color.BLACK, 1));

        // 힌트 보여주는 창
        hintLabel = new JLabel("힌트: 문제 시작 후 일정 시간이 지나면 공개됩니다.", SwingConstants.CENTER);
        hintLabel.setFont(new Font("맑은 고딕", Font.PLAIN, 12));
        hintLabel.setOpaque(true);
        hintLabel.setBackground(new Color(255, 250, 220));
        hintLabel.setBorder(BorderFactory.createLineBorder(new Color(210, 195, 140), 1));
        hintLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        hintLabel.setMaximumSize(new Dimension(480, 28));
        hintLabel.setPreferredSize(new Dimension(480, 28));

        // 입력창 + 입력모드/채팅범위 + 이모티콘 + 아이템 버튼 2종
        JPanel inputRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 0));
        inputRow.setOpaque(false);
        inputRow.setMaximumSize(new Dimension(590, 36));

        chatScopeBtn = new JButton("전체");
        chatScopeBtn.setFont(new Font("맑은 고딕", Font.BOLD, 11));
        chatScopeBtn.setMargin(new Insets(3, 6, 3, 6));
        chatScopeBtn.setVisible(false);

        inputModeLabel = new JLabel("[채팅]");
        inputModeLabel.setFont(new Font("맑은 고딕", Font.BOLD, 12));
        inputModeLabel.setForeground(new Color(60, 100, 180));

        roomInputField = new JTextField(15);
        roomInputField.setFont(new Font("맑은 고딕", Font.PLAIN, 13));
        roomInputField.setPreferredSize(new Dimension(170, 28));

        roomEmoticonBtn = new JButton("이모티콘");
        roomEmoticonBtn.setMargin(new Insets(3, 6, 3, 6));

        banItemBtn = new JButton("입력금지");
        banItemBtn.setMargin(new Insets(3, 6, 3, 6));
        doubleItemBtn = new JButton("점수2배");
        doubleItemBtn.setMargin(new Insets(3, 6, 3, 6));
        banItemBtn.setEnabled(false);
        doubleItemBtn.setEnabled(false);

        inputRow.add(chatScopeBtn);
        inputRow.add(inputModeLabel);
        inputRow.add(roomInputField);
        inputRow.add(roomEmoticonBtn);
        inputRow.add(banItemBtn);
        inputRow.add(doubleItemBtn);

        quizBox.add(quizQuestionLabel);
        quizBox.add(Box.createVerticalStrut(12));
        quizBox.add(chosungLabel);
        quizBox.add(Box.createVerticalStrut(10));
        quizBox.add(hintLabel);
        quizBox.add(Box.createVerticalStrut(12));
        quizBox.add(inputRow);

        quizWrapper.add(quizBox);

        topWhiteBox.add(headerPanel, BorderLayout.NORTH);
        topWhiteBox.add(quizWrapper, BorderLayout.CENTER);

        // 2. 아래쪽 4명 유저 카드 영역
        JPanel usersPanel = new JPanel(new GridLayout(1, 4, 10, 0));
        usersPanel.setOpaque(false);
        usersPanel.setPreferredSize(new Dimension(760, 250));

        for (int i = 0; i < 4; i++) {
            userCards[i] = new UserCard();
            usersPanel.add(userCards[i]);
        }

        panel.add(topWhiteBox, BorderLayout.CENTER);
        panel.add(usersPanel, BorderLayout.SOUTH);

        // ===============================
        // 게임방 버튼/입력 액션
        // ===============================

        // 문제 진행 시간이면 정답으로 보내고, 대기/종료/다음문제 대기중엔 채팅(전체/팀/귓속말)으로 보냄
        roomInputField.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (isInputLocked) {
                    return;
                }
                String text = roomInputField.getText().trim();
                if (text.isEmpty() || currentRoomId.isEmpty()) {
                    return;
                }

                if (!isRoundActive && text.startsWith("/w ")) {
                    if (trySendWhisper(text)) {
                        roomInputField.setText("");
                    }
                    return;
                }

                if (!isRoundActive && Protocol.MODE_TEAM.equals(currentRoomMode) && text.startsWith("/t ")) {
                    String teamMsg = text.substring(3).trim();
                    if (teamMsg.isEmpty()) {
                        return;
                    }
                    if (Protocol.hasReservedDelims(teamMsg)) {
                        JOptionPane.showMessageDialog(ClientGUI.this, "입력에 구분자(|, ;, ,)를 사용할 수 없습니다.");
                        return;
                    }
                    clientSocket.sendMessage(Protocol.build(Protocol.TEAM_CHAT, currentRoomId, teamMsg));
                    roomInputField.setText("");
                    return;
                }

                if (Protocol.hasReservedDelims(text)) {
                    JOptionPane.showMessageDialog(ClientGUI.this, "입력에 구분자(|, ;, ,)를 사용할 수 없습니다.");
                    return;
                }

                if (isRoundActive) {
                    clientSocket.sendMessage(Protocol.build(Protocol.SUBMIT_ANSWER, currentRoomId, text));
                } else if (Protocol.MODE_TEAM.equals(currentRoomMode) && isTeamChatMode) {
                    clientSocket.sendMessage(Protocol.build(Protocol.TEAM_CHAT, currentRoomId, text));
                } else {
                    clientSocket.sendMessage(Protocol.build(Protocol.CHAT, currentRoomId, text));
                }
                roomInputField.setText("");
            }
        });

        // 팀전 방 전체/팀 채팅 전환 버튼
        chatScopeBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                isTeamChatMode = !isTeamChatMode;
                updateChatScopeButton();
            }
        });

        // 게임방 이모티콘 버튼
        roomEmoticonBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!currentRoomId.isEmpty()) {
                    showEmoticonPopup(roomEmoticonBtn, currentRoomId);
                }
            }
        });

        // 팀 변경 버튼 (팀전 대기 중에만 동작)
        changeTeamBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!currentRoomId.isEmpty() && Protocol.MODE_TEAM.equals(currentRoomMode) && !isGamePlaying) {
                    clientSocket.sendMessage(Protocol.build(Protocol.CHANGE_TEAM, currentRoomId));
                }
            }
        });

        // 라운드 진행 중 실시간 타이핑 공유 (TYPING|방번호|입력중인글자)
        roomInputField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                sendTypingStatus();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                sendTypingStatus();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                sendTypingStatus();
            }
        });

        // 입력금지 아이템 버튼: 다른 참가자를 선택해서 USE_ITEM 전송
        banItemBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!isGamePlaying || currentRoomId.isEmpty()) {
                    return;
                }
                ArrayList<String> targets = new ArrayList<>();
                for (int i = 0; i < 4; i++) {
                    String name = userCards[i].getUserName();
                    if (!name.isEmpty() && !name.equals(myNickname)) {
                        targets.add(name);
                    }
                }
                if (targets.isEmpty()) {
                    JOptionPane.showMessageDialog(ClientGUI.this, "방해할 상대 참가자가 없습니다.");
                    return;
                }
                Object selected = JOptionPane.showInputDialog(
                        ClientGUI.this,
                        "입력 금지 아이템을 사용할 대상을 선택하세요.",
                        "입력 금지 아이템",
                        JOptionPane.QUESTION_MESSAGE,
                        null,
                        targets.toArray(),
                        targets.get(0)
                );
                if (selected != null) {
                    clientSocket.sendMessage(Protocol.build(Protocol.USE_ITEM, currentRoomId, Protocol.ITEM_BAN_INPUT, String.valueOf(selected)));
                }
            }
        });

        // 점수2배 아이템 버튼: 서버에 USE_ITEM 전송
        doubleItemBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!isGamePlaying || currentRoomId.isEmpty()) {
                    return;
                }
                clientSocket.sendMessage(Protocol.build(Protocol.USE_ITEM, currentRoomId, Protocol.ITEM_DOUBLE_SCORE));
            }
        });

        startBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (currentRoomId.isEmpty()) {
                    return;
                }
                if (myNickname.equals(currentHost)) {
                    clientSocket.sendMessage(Protocol.build(Protocol.GAME_START, currentRoomId));
                } else {
                    clientSocket.sendMessage(Protocol.build(Protocol.READY, currentRoomId));
                }
            }
        });

        leaveBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // 서버한테 방 나간다고 알리고 LEAVE_OK 받으면 로비로 감
                if (!currentRoomId.isEmpty()) {
                    clientSocket.sendMessage(Protocol.build(Protocol.LEAVE_ROOM, currentRoomId));
                } else {
                    showScreen(SCREEN_LOBBY);
                }
            }
        });

        return panel;
    }

    // 라운드 중 입력 중인 글자를 서버로 실시간 전송
    private void sendTypingStatus() {
        if (!isConnected || !isRoundActive || isInputLocked || currentRoomId.isEmpty()) {
            return;
        }
        String text = Protocol.sanitizeField(roomInputField.getText());
        if (text.equals(lastSentTyping)) {
            return;
        }
        lastSentTyping = text;
        clientSocket.sendMessage(Protocol.build(Protocol.TYPING, currentRoomId, text));
    }

    // 입력 모드 라벨이랑 상태 한번에 바꾸는 함수
    private void setRoundInputMode(boolean active) {
        isRoundActive = active;
        if (isInputLocked) {
            return;
        }
        if (active) {
            inputModeLabel.setText("[정답]");
            inputModeLabel.setForeground(new Color(0, 140, 60));
        } else {
            updateChatScopeButton();
        }
    }

    // 전체 / 팀 채팅 토글 버튼 및 입력 라벨 갱신
    private void updateChatScopeButton() {
        boolean isTeamRoom = Protocol.MODE_TEAM.equals(currentRoomMode);
        chatScopeBtn.setVisible(isTeamRoom);
        if (!isTeamRoom) {
            isTeamChatMode = false;
        }
        if (isTeamChatMode && isTeamRoom) {
            chatScopeBtn.setText("팀");
            chatScopeBtn.setForeground(new Color(180, 60, 140));
            if (!isRoundActive && !isInputLocked) {
                inputModeLabel.setText("[팀채팅]");
                inputModeLabel.setForeground(new Color(180, 60, 140));
            }
        } else {
            chatScopeBtn.setText("전체");
            chatScopeBtn.setForeground(Color.BLACK);
            if (!isRoundActive && !isInputLocked) {
                inputModeLabel.setText("[채팅]");
                inputModeLabel.setForeground(new Color(60, 100, 180));
            }
        }
    }

    // /w 대상닉네임 내용 형식 파싱 및 WHISPER 전송
    private boolean trySendWhisper(String rawText) {
        String[] parts = rawText.split("\\s+", 3);
        if (parts.length < 3 || parts[1].trim().isEmpty() || parts[2].trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "귓속말 사용법: /w 대상닉네임 내용");
            return false;
        }
        String target = parts[1].trim();
        String msg = parts[2].trim();
        if (target.equals(myNickname)) {
            JOptionPane.showMessageDialog(this, "본인에게는 귓속말을 보낼 수 없습니다.");
            return false;
        }
        if (Protocol.hasReservedDelims(target) || Protocol.hasReservedDelims(msg)) {
            JOptionPane.showMessageDialog(this, "입력에 구분자(|, ;, ,)를 사용할 수 없습니다.");
            return false;
        }
        clientSocket.sendMessage(Protocol.build(Protocol.WHISPER, target, msg));
        return true;
    }

    // 이모티콘 2x3 선택 팝업 열기
    private void showEmoticonPopup(Component invoker, final String targetRoomId) {
        final JPopupMenu popup = new JPopupMenu();
        JPanel grid = new JPanel(new GridLayout(2, 3, 6, 6));
        grid.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        grid.setBackground(Color.WHITE);

        for (int i = 0; i < EmoticonManager.EMOTICON_IDS.length; i++) {
            final String emoticonId = EmoticonManager.EMOTICON_IDS[i];
            String label = EmoticonManager.EMOTICON_LABELS[i];
            ImageIcon icon = EmoticonManager.getIcon(emoticonId, 36);

            JButton btn = new JButton(icon != null ? null : label);
            if (icon != null) {
                btn.setIcon(icon);
            }
            btn.setToolTipText(label);
            btn.setPreferredSize(new Dimension(52, 52));
            btn.setFocusPainted(false);
            btn.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    popup.setVisible(false);
                    clientSocket.sendMessage(Protocol.build(Protocol.EMOTICON, targetRoomId, emoticonId));
                }
            });
            grid.add(btn);
        }

        popup.add(grid);
        popup.show(invoker, 0, -135);
    }

    // 로비 JTextPane에 색상 텍스트 추가
    private void appendLobbyText(String text, Color color) {
        try {
            StyledDocument doc = lobbyChatPane.getStyledDocument();
            SimpleAttributeSet attrs = new SimpleAttributeSet();
            StyleConstants.setForeground(attrs, color);
            StyleConstants.setFontFamily(attrs, "맑은 고딕");
            StyleConstants.setFontSize(attrs, 12);
            doc.insertString(doc.getLength(), text + "\n", attrs);
            lobbyChatPane.setCaretPosition(doc.getLength());
        } catch (Exception ignored) {
        }
    }

    // 로비 JTextPane에 이모티콘 이미지 추가
    private void appendLobbyEmoticon(String sender, String emoticonId) {
        try {
            StyledDocument doc = lobbyChatPane.getStyledDocument();
            SimpleAttributeSet attrs = new SimpleAttributeSet();
            StyleConstants.setForeground(attrs, Color.BLACK);
            StyleConstants.setFontFamily(attrs, "맑은 고딕");
            StyleConstants.setFontSize(attrs, 12);
            doc.insertString(doc.getLength(), sender + " : ", attrs);

            ImageIcon icon = EmoticonManager.getIcon(emoticonId, 32);
            if (icon != null) {
                lobbyChatPane.setCaretPosition(doc.getLength());
                lobbyChatPane.insertIcon(icon);
                doc.insertString(doc.getLength(), "\n", attrs);
            } else {
                doc.insertString(doc.getLength(), "[이모티콘: " + EmoticonManager.getLabel(emoticonId) + "]\n", attrs);
            }
            lobbyChatPane.setCaretPosition(doc.getLength());
        } catch (Exception ignored) {
        }
    }

    // 팀전 방 상단 RED vs BLUE 점수 합계 갱신
    private void updateTeamScoreDisplay() {
        boolean isTeamRoom = Protocol.MODE_TEAM.equals(currentRoomMode);
        teamScoreLabel.setVisible(isTeamRoom);
        if (!isTeamRoom) {
            return;
        }
        int redTotal = 0;
        int blueTotal = 0;
        for (int i = 0; i < 4; i++) {
            String name = userCards[i].getUserName();
            if (!name.isEmpty()) {
                int sc = userCards[i].getScoreValue();
                if (Protocol.TEAM_RED.equals(userCards[i].getTeam())) {
                    redTotal += sc;
                } else if (Protocol.TEAM_BLUE.equals(userCards[i].getTeam())) {
                    blueTotal += sc;
                }
            }
        }
        teamScoreLabel.setText("RED " + redTotal + " : " + blueTotal + " BLUE");
    }

    // 특정 유저 찾아서 이모티콘 말풍선 띄우기
    public void showUserEmoticonBubble(String nickname, String emoticonId) {
        for (int i = 0; i < 4; i++) {
            if (nickname.equals(userCards[i].getUserName())) {
                userCards[i].showEmoticonBubble(emoticonId);
                return;
            }
        }
    }

    // 특정 유저 찾아서 말풍선 띄우기
    public void showUserBubble(String nickname, String type, String text) {
        for (int i = 0; i < 4; i++) {
            if (nickname.equals(userCards[i].getUserName())) {
                userCards[i].showBubble(type, text);
                return;
            }
        }
    }

    // ===============================
    // 유저 1명 카드 (말풍선 + 아이콘 + 상태 + 팀 색상)
    // ===============================
    private class UserCard extends JPanel {
        private String userName = "";
        private String team = Protocol.TEAM_NONE;
        private int scoreValue = 0;
        private String currentBubbleType = "";
        private JPanel bodyPanel;
        private JLabel bubbleLabel;
        private JLabel nameLabel;
        private JLabel scoreLabel;
        private JLabel statusLabel;
        private PersonIconPanel iconPanel;
        private Timer bubbleTimer;

        public UserCard() {
            setLayout(new BorderLayout(0, 4));
            setOpaque(false);

            // 1) 아이콘 위 말풍선 자리 (평소엔 숨겨둠)
            JPanel bubbleBox = new JPanel(new BorderLayout());
            bubbleBox.setOpaque(false);
            bubbleBox.setPreferredSize(new Dimension(0, 54));

            bubbleLabel = new JLabel("", SwingConstants.CENTER);
            bubbleLabel.setFont(new Font("맑은 고딕", Font.PLAIN, 12));
            bubbleLabel.setOpaque(true);
            bubbleLabel.setVisible(false);
            bubbleBox.add(bubbleLabel, BorderLayout.SOUTH);

            // 2) 사람 아이콘 + 닉네임 + 점수 박스
            bodyPanel = new JPanel(new BorderLayout(0, 4));
            bodyPanel.setBackground(Color.WHITE);
            bodyPanel.setBorder(BorderFactory.createLineBorder(new Color(190, 190, 190), 1));
            bodyPanel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            // 다른 유저 카드 클릭 시 입력창에 '/w 닉네임 ' 자동 채우기
            bodyPanel.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (!userName.isEmpty() && !userName.equals(myNickname) && !isRoundActive && !isInputLocked) {
                        roomInputField.setText("/w " + userName + " ");
                        roomInputField.requestFocusInWindow();
                    }
                }
            });

            iconPanel = new PersonIconPanel();
            bodyPanel.add(iconPanel, BorderLayout.CENTER);

            JPanel infoBox = new JPanel(new GridLayout(2, 1));
            infoBox.setOpaque(false);
            infoBox.setBorder(BorderFactory.createEmptyBorder(0, 4, 6, 4));

            nameLabel = new JLabel("-", SwingConstants.CENTER);
            nameLabel.setFont(new Font("맑은 고딕", Font.BOLD, 13));
            scoreLabel = new JLabel("", SwingConstants.CENTER);
            scoreLabel.setFont(new Font("맑은 고딕", Font.PLAIN, 12));

            infoBox.add(nameLabel);
            infoBox.add(scoreLabel);
            bodyPanel.add(infoBox, BorderLayout.SOUTH);

            // 3) 아래쪽 상태 표시 (READY 등)
            statusLabel = new JLabel("", SwingConstants.CENTER);
            statusLabel.setFont(new Font("맑은 고딕", Font.BOLD, 12));
            statusLabel.setOpaque(true);
            statusLabel.setBackground(Color.WHITE);
            statusLabel.setBorder(BorderFactory.createLineBorder(new Color(190, 190, 190), 1));
            statusLabel.setPreferredSize(new Dimension(0, 28));

            add(bubbleBox, BorderLayout.NORTH);
            add(bodyPanel, BorderLayout.CENTER);
            add(statusLabel, BorderLayout.SOUTH);

            // 4초 지나면 말풍선 자동으로 지우기
            bubbleTimer = new Timer(4000, new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    bubbleLabel.setVisible(false);
                    bubbleLabel.setIcon(null);
                    currentBubbleType = "";
                }
            });
            bubbleTimer.setRepeats(false);
        }

        public String getUserName() {
            return userName;
        }

        public String getTeam() {
            return team;
        }

        public int getScoreValue() {
            return scoreValue;
        }

        public void setUser(String name, String score, String state, String team) {
            // 다른 사람으로 자리 바뀐 경우에만 말풍선 지움 (점수만 바뀔 땐 말풍선 유지)
            if (!this.userName.equals(name)) {
                bubbleLabel.setVisible(false);
                bubbleLabel.setIcon(null);
                bubbleTimer.stop();
                currentBubbleType = "";
            }
            this.userName = name;
            this.team = (team == null || team.isEmpty()) ? Protocol.TEAM_NONE : team;
            try {
                this.scoreValue = Integer.parseInt(score);
            } catch (NumberFormatException ignored) {
                this.scoreValue = 0;
            }

            boolean isHost = "HOST".equals(state);
            String hostMark = isHost ? "[방장] " : "";
            String teamMark = "";
            if (Protocol.TEAM_RED.equals(this.team)) {
                teamMark = "[RED] ";
                bodyPanel.setBorder(BorderFactory.createLineBorder(new Color(220, 80, 80), 2));
            } else if (Protocol.TEAM_BLUE.equals(this.team)) {
                teamMark = "[BLUE] ";
                bodyPanel.setBorder(BorderFactory.createLineBorder(new Color(70, 120, 220), 2));
            } else {
                bodyPanel.setBorder(BorderFactory.createLineBorder(new Color(190, 190, 190), 1));
            }

            nameLabel.setText(teamMark + hostMark + name);
            scoreLabel.setText(score + "점");
            iconPanel.setOccupied(true);

            if (!isGamePlaying) {
                if (isHost) {
                    statusLabel.setText("방장");
                } else if ("READY".equals(state)) {
                    statusLabel.setText("READY");
                } else {
                    statusLabel.setText("대기중");
                }
            }
        }

        public void clearUser() {
            this.userName = "";
            this.team = Protocol.TEAM_NONE;
            this.scoreValue = 0;
            this.currentBubbleType = "";
            nameLabel.setText("-");
            scoreLabel.setText("");
            statusLabel.setText("");
            bodyPanel.setBorder(BorderFactory.createLineBorder(new Color(190, 190, 190), 1));
            iconPanel.setOccupied(false);
            bubbleLabel.setVisible(false);
            bubbleLabel.setIcon(null);
            bubbleTimer.stop();
        }

        public void setStatusText(String text) {
            statusLabel.setText(text);
        }

        public void setScoreText(String score) {
            try {
                this.scoreValue = Integer.parseInt(score);
            } catch (NumberFormatException ignored) {
                this.scoreValue = 0;
            }
            scoreLabel.setText(score + "점");
        }

        // 타이핑 말풍선이 떠 있을 때만 지우기 (오답/정답 말풍선은 건드리지 않음)
        public void clearTypingBubble() {
            if ("TYPING".equals(currentBubbleType)) {
                bubbleLabel.setVisible(false);
                bubbleLabel.setIcon(null);
                bubbleTimer.stop();
                currentBubbleType = "";
            }
        }

        // 이모티콘 이미지 말풍선 출력
        public void showEmoticonBubble(String emoticonId) {
            this.currentBubbleType = "EMOTICON";
            ImageIcon icon = EmoticonManager.getIcon(emoticonId, 42);
            if (icon != null) {
                bubbleLabel.setText("");
                bubbleLabel.setIcon(icon);
            } else {
                bubbleLabel.setIcon(null);
                bubbleLabel.setText("[" + EmoticonManager.getLabel(emoticonId) + "]");
            }
            bubbleLabel.setBackground(Color.WHITE);
            bubbleLabel.setForeground(Color.BLACK);
            bubbleLabel.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(150, 150, 150), 1),
                    BorderFactory.createEmptyBorder(2, 6, 2, 6)
            ));
            bubbleLabel.setVisible(true);
            bubbleTimer.restart();
        }

        // 받은 사진을 말풍선에 띄움
        public void showImageBubble(ImageIcon icon) {
            currentBubbleType = "IMAGE";
            // 말풍선 칸이 작아서 높이 40 으로 줄임
            Image img = icon.getImage();
            Image changeImg = img.getScaledInstance(-1, 40, Image.SCALE_SMOOTH);
            bubbleLabel.setText("");
            bubbleLabel.setIcon(new ImageIcon(changeImg));
            bubbleLabel.setBackground(Color.WHITE);
            bubbleLabel.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(120, 120, 120), 1),
                    BorderFactory.createEmptyBorder(2, 6, 2, 6)
            ));
            bubbleLabel.setVisible(true);
            bubbleTimer.restart();
        }

        // 효과음 말풍선
        public void showSoundBubble(String name) {
            currentBubbleType = "SOUND";
            bubbleLabel.setIcon(null);
            bubbleLabel.setText("[효과음] " + name);
            bubbleLabel.setBackground(new Color(225, 240, 255));
            bubbleLabel.setForeground(new Color(40, 90, 170));
            bubbleLabel.setFont(new Font("맑은 고딕", Font.BOLD, 12));
            bubbleLabel.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(120, 160, 220), 1),
                    BorderFactory.createEmptyBorder(5, 6, 5, 6)
            ));
            bubbleLabel.setVisible(true);
            bubbleTimer.restart();
        }

        // 채팅 / 팀채팅 / 귓속말 / 정답 / 오답 / 아이템 / 타이핑에 따라 말풍선 색깔이랑 문구 다르게 띄움
        public void showBubble(String type, String text) {
            this.currentBubbleType = type;
            bubbleLabel.setIcon(null);
            if ("CORRECT".equals(type)) {
                bubbleLabel.setText("<html><center>★ 정답! ★<br>" + text + "</center></html>");
                bubbleLabel.setBackground(new Color(200, 245, 200));
                bubbleLabel.setForeground(new Color(0, 120, 40));
                bubbleLabel.setFont(new Font("맑은 고딕", Font.BOLD, 12));
                bubbleLabel.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(40, 160, 70), 2),
                        BorderFactory.createEmptyBorder(4, 6, 4, 6)
                ));
            } else if ("WRONG".equals(type)) {
                bubbleLabel.setText("[오답] " + text);
                bubbleLabel.setBackground(new Color(255, 225, 225));
                bubbleLabel.setForeground(new Color(180, 40, 40));
                bubbleLabel.setFont(new Font("맑은 고딕", Font.PLAIN, 12));
                bubbleLabel.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(210, 120, 120), 1),
                        BorderFactory.createEmptyBorder(5, 6, 5, 6)
                ));
            } else if ("ITEM".equals(type)) {
                bubbleLabel.setText("[아이템] " + text);
                bubbleLabel.setBackground(new Color(255, 240, 200));
                bubbleLabel.setForeground(new Color(170, 95, 0));
                bubbleLabel.setFont(new Font("맑은 고딕", Font.BOLD, 12));
                bubbleLabel.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(220, 150, 40), 1),
                        BorderFactory.createEmptyBorder(5, 6, 5, 6)
                ));
            } else if ("WHISPER".equals(type)) {
                bubbleLabel.setText("[귓속말] " + text);
                bubbleLabel.setBackground(new Color(242, 230, 255));
                bubbleLabel.setForeground(new Color(110, 40, 170));
                bubbleLabel.setFont(new Font("맑은 고딕", Font.PLAIN, 12));
                bubbleLabel.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(150, 90, 210), 1),
                        BorderFactory.createEmptyBorder(5, 6, 5, 6)
                ));
            } else if ("TEAM_CHAT".equals(type)) {
                bubbleLabel.setText("[팀] " + text);
                if (Protocol.TEAM_RED.equals(this.team)) {
                    bubbleLabel.setBackground(new Color(255, 235, 235));
                    bubbleLabel.setForeground(new Color(180, 40, 40));
                    bubbleLabel.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(new Color(220, 80, 80), 1),
                            BorderFactory.createEmptyBorder(5, 6, 5, 6)
                    ));
                } else {
                    bubbleLabel.setBackground(new Color(230, 242, 255));
                    bubbleLabel.setForeground(new Color(40, 90, 190));
                    bubbleLabel.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(new Color(70, 120, 220), 1),
                            BorderFactory.createEmptyBorder(5, 6, 5, 6)
                    ));
                }
                bubbleLabel.setFont(new Font("맑은 고딕", Font.BOLD, 12));
            } else if ("TYPING".equals(type)) {
                bubbleLabel.setText("입력중: " + text);
                bubbleLabel.setBackground(new Color(245, 245, 245));
                bubbleLabel.setForeground(Color.GRAY);
                bubbleLabel.setFont(new Font("맑은 고딕", Font.PLAIN, 11));
                bubbleLabel.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(180, 180, 180), 1),
                        BorderFactory.createEmptyBorder(5, 6, 5, 6)
                ));
            } else {
                // 일반 채팅 말풍선
                bubbleLabel.setText(text);
                bubbleLabel.setBackground(Color.WHITE);
                bubbleLabel.setForeground(Color.BLACK);
                bubbleLabel.setFont(new Font("맑은 고딕", Font.PLAIN, 12));
                bubbleLabel.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(120, 120, 120), 1),
                        BorderFactory.createEmptyBorder(5, 6, 5, 6)
                ));
            }

            bubbleLabel.setVisible(true);
            bubbleTimer.restart();
        }
    }

    // 시안처럼 사람 아이콘 간단하게 그리는 패널
    private class PersonIconPanel extends JPanel {
        private boolean occupied = false;

        public PersonIconPanel() {
            setOpaque(false);
        }

        public void setOccupied(boolean occupied) {
            this.occupied = occupied;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (occupied) {
                g2.setColor(Color.BLACK);
            } else {
                g2.setColor(new Color(210, 210, 210));
            }
            g2.setStroke(new BasicStroke(4));

            int cx = getWidth() / 2;
            int cy = getHeight() / 2;
            // 머리 원
            g2.drawOval(cx - 16, cy - 32, 32, 32);
            // 어깨 반원
            g2.drawArc(cx - 32, cy + 4, 64, 52, 0, 180);
        }
    }

    // ===============================
    // 화면 전환, 서버 응답 처리 (콜백)
    // ===============================
    public void showScreen(String screenName) {
        cardLayout.show(mainContainer, screenName);
    }

    // 소켓 통신 응답 처리
    public void onLoginSuccess() {
        lobbyUserLabel.setText("로비 (" + myNickname + ")");
        showScreen(SCREEN_LOBBY);
        // 사진, 효과음용 연결도 같이 접속
        objSocket.connect(myNickname);
        clientSocket.sendMessage(Protocol.REQ_ROOM_LIST);
    }

    public void onLoginFail(String reason) {
        JOptionPane.showMessageDialog(this, reason);
    }

    public void updateRoomList(String roomData) {
        roomTableModel.setRowCount(0);
        if (roomData == null || roomData.trim().isEmpty()) {
            return;
        }

        String[] rooms = roomData.split(Protocol.LIST_DELIM);
        for (String room : rooms) {
            String[] info = room.split(Protocol.ITEM_DELIM);
            if (info.length >= 6) {
                String modeText = Protocol.MODE_TEAM.equals(info[5]) || "팀전".equals(info[5]) ? "팀전" : "개인전";
                roomTableModel.addRow(new Object[]{info[0], info[1], info[2], info[3], info[4], modeText});
            } else if (info.length >= 5) {
                roomTableModel.addRow(new Object[]{info[0], info[1], info[2], info[3], info[4], "개인전"});
            } else if (info.length >= 4) {
                roomTableModel.addRow(new Object[]{info[0], info[1], info[2], info[3], "공개", "개인전"});
            } else if (info.length >= 3) {
                roomTableModel.addRow(new Object[]{info[0], info[1], info[2], "대기중", "공개", "개인전"});
            }
        }
    }

    public void appendChatMessage(String sender, String message) {
        if (currentRoomId.isEmpty()) {
            appendLobbyText(sender + " : " + message, Color.BLACK);
        } else {
            showUserBubble(sender, "CHAT", message);
        }
    }

    public void onEnterRoomSuccess(String roomId, String roomTitle) {
        onEnterRoomSuccess(roomId, roomTitle, pendingRoomMode);
    }

    public void onEnterRoomSuccess(String roomId, String roomTitle, String roomMode) {
        currentRoomId = roomId;
        currentRoomTitle = roomTitle;
        if (roomMode != null && !roomMode.trim().isEmpty()) {
            currentRoomMode = Protocol.MODE_TEAM.equals(roomMode) || "팀전".equals(roomMode)
                    ? Protocol.MODE_TEAM : Protocol.MODE_SOLO;
        } else {
            currentRoomMode = pendingRoomMode;
        }
        currentHost = "";
        myTeam = Protocol.TEAM_NONE;
        currentRound = 0;
        isGamePlaying = false;
        isReady = false;
        isInputLocked = false;
        isTeamChatMode = false;
        lastSentTyping = "";
        serverTeamWinner = "";
        serverRedScore = "";
        serverBlueScore = "";
        stopNextRoundTimer();
        setRoundInputMode(false);

        boolean isTeamRoom = Protocol.MODE_TEAM.equals(currentRoomMode);
        roomInfoLabel.setText("[" + roomId + "] " + roomTitle + (isTeamRoom ? " (팀전)" : " (개인전)"));
        changeTeamBtn.setVisible(isTeamRoom);
        changeTeamBtn.setEnabled(isTeamRoom);
        updateTeamScoreDisplay();
        updateChatScopeButton();

        roundLabel.setText("대기중");
        timerLabel.setText("0초");
        quizQuestionLabel.setText("방장이 게임을 시작할 때까지 기다려주세요.");
        chosungLabel.setText("대기중");
        hintLabel.setText("힌트: 문제 시작 후 일정 시간이 지나면 공개됩니다.");
        roomInputField.setText("");
        roomInputField.setEnabled(true);
        startBtn.setText("게임 시작");
        startBtn.setEnabled(false);
        banItemBtn.setEnabled(false);
        doubleItemBtn.setEnabled(false);

        for (int i = 0; i < 4; i++) {
            userCards[i].clearUser();
        }
        showScreen(SCREEN_ROOM);
    }

    public void onRoomFail(String reason) {
        JOptionPane.showMessageDialog(this, reason);
    }

    public void onLeaveRoomSuccess() {
        currentRoomId = "";
        currentRoomTitle = "";
        currentRoomMode = Protocol.MODE_SOLO;
        pendingRoomMode = Protocol.MODE_SOLO;
        currentHost = "";
        myTeam = Protocol.TEAM_NONE;
        currentRound = 0;
        isGamePlaying = false;
        isReady = false;
        isInputLocked = false;
        isTeamChatMode = false;
        lastSentTyping = "";
        serverTeamWinner = "";
        serverRedScore = "";
        serverBlueScore = "";
        stopNextRoundTimer();
        roomInputField.setEnabled(true);
        changeTeamBtn.setVisible(false);
        teamScoreLabel.setVisible(false);
        setRoundInputMode(false);
        for (int i = 0; i < 4; i++) {
            userCards[i].clearUser();
        }
        showScreen(SCREEN_LOBBY);
        clientSocket.sendMessage(Protocol.REQ_ROOM_LIST);
    }

    public void updateRoomUsers(String userData) {
        if (userData == null || userData.trim().isEmpty()) {
            for (int i = 0; i < 4; i++) {
                userCards[i].clearUser();
            }
            updateTeamScoreDisplay();
            return;
        }

        String[] users = userData.split(Protocol.LIST_DELIM);
        int count = 0;
        boolean hasTeamInfo = false;
        for (int i = 0; i < users.length && i < 4; i++) {
            String[] info = users[i].split(Protocol.ITEM_DELIM);
            if (info.length >= 3) {
                String name = info[0];
                String score = info[1];
                String state = info[2];
                String team = info.length >= 4 ? info[3] : Protocol.TEAM_NONE;

                if (Protocol.TEAM_RED.equals(team) || Protocol.TEAM_BLUE.equals(team)) {
                    hasTeamInfo = true;
                }
                if ("HOST".equals(state)) {
                    currentHost = name;
                }
                if (name.equals(myNickname)) {
                    isReady = "READY".equals(state);
                    myTeam = team;
                }

                userCards[count].setUser(name, score, state, team);
                count++;
            }
        }

        // 서버가 팀 정보를 내려주면 방 모드를 팀전으로 동기화
        if (hasTeamInfo && !Protocol.MODE_TEAM.equals(currentRoomMode)) {
            currentRoomMode = Protocol.MODE_TEAM;
            roomInfoLabel.setText("[" + currentRoomId + "] " + currentRoomTitle + " (팀전)");
            changeTeamBtn.setVisible(true);
            changeTeamBtn.setEnabled(!isGamePlaying);
            updateChatScopeButton();
        }

        // 남은 빈 칸만 비워주기
        for (int i = count; i < 4; i++) {
            userCards[i].clearUser();
        }

        updateTeamScoreDisplay();
        updateStartButtonState();
    }

    public void onHostChanged(String newHost) {
        currentHost = newHost;
        // 방장 바뀐 거 카드에 바로 반영해주기
        for (int i = 0; i < 4; i++) {
            String name = userCards[i].getUserName();
            if (!name.isEmpty()) {
                String team = userCards[i].getTeam();
                String teamMark = Protocol.TEAM_RED.equals(team) ? "[RED] " : (Protocol.TEAM_BLUE.equals(team) ? "[BLUE] " : "");
                userCards[i].nameLabel.setText(teamMark + (name.equals(currentHost) ? "[방장] " : "") + name);
            }
        }
        updateStartButtonState();
    }

    // 방장은 게임 시작 버튼, 참가자는 준비 / 준비 해제 버튼으로 보여줌
    private void updateStartButtonState() {
        boolean isHost = myNickname.equals(currentHost);
        if (isHost) {
            isReady = false;
            startBtn.setText("게임 시작");
            startBtn.setEnabled(!isGamePlaying);
        } else {
            startBtn.setText(isReady ? "준비 해제" : "준비");
            startBtn.setEnabled(!isGamePlaying);
        }
    }

    private void stopNextRoundTimer() {
        if (nextRoundTimer != null && nextRoundTimer.isRunning()) {
            nextRoundTimer.stop();
        }
    }

    // 다음 라운드 시작 전 카운트다운 표시 (서버 대기시간 3초에 맞춤)
    private void startNextRoundCountdown(final String baseMsg) {
        stopNextRoundTimer();
        nextRoundWaitSec = 3;
        timerLabel.setText("다음 " + nextRoundWaitSec + "초");
        quizQuestionLabel.setText(baseMsg + " (" + nextRoundWaitSec + "초 후 다음 라운드)");

        nextRoundTimer = new Timer(1000, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                nextRoundWaitSec--;
                if (nextRoundWaitSec > 0) {
                    timerLabel.setText("다음 " + nextRoundWaitSec + "초");
                    quizQuestionLabel.setText(baseMsg + " (" + nextRoundWaitSec + "초 후 다음 라운드)");
                } else {
                    stopNextRoundTimer();
                    timerLabel.setText("0초");
                }
            }
        });
        nextRoundTimer.start();
    }

    public void onServerError(String reason) {
        JOptionPane.showMessageDialog(this, reason);
    }

    public void onGameStart() {
        isGamePlaying = true;
        isReady = false;
        isInputLocked = false;
        lastSentTyping = "";
        serverTeamWinner = "";
        serverRedScore = "";
        serverBlueScore = "";
        currentRound = 0;
        stopNextRoundTimer();
        roomInputField.setEnabled(true);
        setRoundInputMode(false);
        startBtn.setEnabled(false);
        changeTeamBtn.setEnabled(false);
        banItemBtn.setEnabled(true);
        doubleItemBtn.setEnabled(true);
        quizQuestionLabel.setText("곧 문제가 시작됩니다...");
        chosungLabel.setText("준비!");
        hintLabel.setText("힌트: 문제 시작 후 일정 시간이 지나면 공개됩니다.");

        for (int i = 0; i < 4; i++) {
            if (!userCards[i].getUserName().isEmpty()) {
                userCards[i].setScoreText("0");
                userCards[i].setStatusText("도전중");
            }
        }
        updateTeamScoreDisplay();
    }

    public void onStartFail(String reason) {
        JOptionPane.showMessageDialog(this, reason);
    }

    public void onShowQuiz(String round, String chosung, String question) {
        stopNextRoundTimer();
        try {
            currentRound = Integer.parseInt(round);
        } catch (NumberFormatException ignored) {
            currentRound++;
        }

        // 문제 나오는 동안에는 채팅창이 정답 입력창으로 바뀜
        lastSentTyping = "";
        setRoundInputMode(true);
        roundLabel.setText(round + " / 5 라운드");
        timerLabel.setText("30초");
        chosungLabel.setText(chosung);
        quizQuestionLabel.setText(question);
        // 문제 설명이 길면 여러 줄로 보이게 함
        quizQuestionLabel.setText("<html><center>" + question + "</center></html>");
        hintLabel.setText("힌트: 아직 공개되지 않았습니다.");
        SoundManager.play(SoundManager.ROUND_NEXT);
        roomInputField.requestFocusInWindow();
    }

    public void onTimerTick(String sec) {
        timerLabel.setText(sec + "초");
    }

    public void onHintOpen(String step, String hint) {
        hintLabel.setText("힌트 " + step + "단계: " + hint);
    }

    public void onAnswerWrong(String word, String reason) {
        SoundManager.play(SoundManager.WRONG);
        showUserBubble(myNickname, "WRONG", word + " (" + reason + ")");
    }

    public void onWrongBroadcast(String userName, String word) {
        showUserBubble(userName, "WRONG", word);
    }

    public void onRoundEnd(String winner, String answer, String point) {
        // 다음 문제 넘어가기 전까지는 다시 채팅 모드로 전환
        lastSentTyping = "";
        setRoundInputMode(false);
        chosungLabel.setText(answer);

        String baseMsg;
        if ("-".equals(winner)) {
            baseMsg = "아쉽네요! 정답은 [" + answer + "] 입니다.";
        } else {
            baseMsg = winner + "님 정답! (+" + point + "점)";
            SoundManager.play(SoundManager.CORRECT);
            showUserBubble(winner, "CORRECT", answer + " (+" + point + "점)");
        }

        if (currentRound < 5) {
            startNextRoundCountdown(baseMsg);
        } else {
            quizQuestionLabel.setText(baseMsg + " 잠시 후 최종 결과가 나옵니다...");
        }
    }

    public void onScoreSync(String scoreData) {
        if (scoreData == null || scoreData.trim().isEmpty()) {
            return;
        }
        String[] users = scoreData.split(Protocol.LIST_DELIM);
        for (String user : users) {
            String[] info = user.split(Protocol.ITEM_DELIM);
            if (info.length >= 2) {
                for (int i = 0; i < 4; i++) {
                    if (info[0].equals(userCards[i].getUserName())) {
                        userCards[i].setScoreText(info[1]);
                    }
                }
            }
        }
        updateTeamScoreDisplay();
    }

    public void onTeamResult(String winner, String redScore, String blueScore) {
        serverTeamWinner = winner != null ? winner : "";
        serverRedScore = redScore != null ? redScore : "0";
        serverBlueScore = blueScore != null ? blueScore : "0";
        if (Protocol.MODE_TEAM.equals(currentRoomMode)) {
            teamScoreLabel.setText("RED " + serverRedScore + " : " + serverBlueScore + " BLUE");
        }
    }

    public void onGameOver(String scoreData) {
        stopNextRoundTimer();
        isGamePlaying = false;
        isReady = false;
        isInputLocked = false;
        lastSentTyping = "";
        currentRound = 0;
        roomInputField.setEnabled(true);
        setRoundInputMode(false);

        roundLabel.setText("대기중");
        timerLabel.setText("0초");
        quizQuestionLabel.setText("게임이 종료되었습니다! 방장이 다시 시작할 수 있습니다.");
        chosungLabel.setText("게임 종료");
        hintLabel.setText("힌트: 문제 시작 후 일정 시간이 지나면 공개됩니다.");
        banItemBtn.setEnabled(false);
        doubleItemBtn.setEnabled(false);
        changeTeamBtn.setEnabled(Protocol.MODE_TEAM.equals(currentRoomMode));

        for (int i = 0; i < 4; i++) {
            String name = userCards[i].getUserName();
            if (!name.isEmpty()) {
                userCards[i].setStatusText(name.equals(currentHost) ? "방장" : "대기중");
            }
        }
        updateStartButtonState();

        // 최종 순위 정리해서 결과 팝업 띄우기 (팀전이면 서버 TEAM_RESULT 우선 반영)
        StringBuilder resultText = new StringBuilder();
        if (Protocol.MODE_TEAM.equals(currentRoomMode)) {
            if (!serverTeamWinner.isEmpty()) {
                if (Protocol.TEAM_RED.equals(serverTeamWinner)) {
                    resultText.append("★ RED 팀 승리! ★\n");
                } else if (Protocol.TEAM_BLUE.equals(serverTeamWinner)) {
                    resultText.append("★ BLUE 팀 승리! ★\n");
                } else {
                    resultText.append("★ 무승부! ★\n");
                }
                resultText.append("RED ").append(serverRedScore).append("점  vs  BLUE ").append(serverBlueScore).append("점\n\n");
            } else {
                int redTotal = 0;
                int blueTotal = 0;
                for (int i = 0; i < 4; i++) {
                    if (!userCards[i].getUserName().isEmpty()) {
                        if (Protocol.TEAM_RED.equals(userCards[i].getTeam())) {
                            redTotal += userCards[i].getScoreValue();
                        } else if (Protocol.TEAM_BLUE.equals(userCards[i].getTeam())) {
                            blueTotal += userCards[i].getScoreValue();
                        }
                    }
                }
                if (redTotal > blueTotal) {
                    resultText.append("★ RED 팀 승리! ★\n");
                } else if (blueTotal > redTotal) {
                    resultText.append("★ BLUE 팀 승리! ★\n");
                } else {
                    resultText.append("★ 무승부! ★\n");
                }
                resultText.append("RED ").append(redTotal).append("점  vs  BLUE ").append(blueTotal).append("점\n\n");
            }
            serverTeamWinner = "";
            serverRedScore = "";
            serverBlueScore = "";
        }

        resultText.append("최종 순위\n\n");
        if (scoreData != null && !scoreData.trim().isEmpty()) {
            String[] users = scoreData.split(Protocol.LIST_DELIM);
            for (int i = 0; i < users.length; i++) {
                String[] info = users[i].split(Protocol.ITEM_DELIM);
                if (info.length >= 2) {
                    resultText.append(i + 1).append("등: ").append(info[0]).append(" (").append(info[1]).append("점)\n");
                }
            }
        }
        JOptionPane.showMessageDialog(this, resultText.toString(), "게임 종료", JOptionPane.INFORMATION_MESSAGE);
    }

    public void onItemApplied(String user, String itemType, String target) {
        if (user.equals(myNickname)) {
            if (Protocol.ITEM_BAN_INPUT.equals(itemType)) {
                banItemBtn.setEnabled(false);
            } else if (Protocol.ITEM_DOUBLE_SCORE.equals(itemType)) {
                doubleItemBtn.setEnabled(false);
            }
        }

        if (Protocol.ITEM_DOUBLE_SCORE.equals(itemType)) {
            showUserBubble(user, "ITEM", "점수 2배 적용!");
        } else if (Protocol.ITEM_BAN_INPUT.equals(itemType)) {
            showUserBubble(user, "ITEM", target + "님 입력 금지!");
        }
    }

    public void onItemFail(String reason) {
        JOptionPane.showMessageDialog(this, reason);
    }

    public void onInputLock(String sec) {
        isInputLocked = true;
        roomInputField.setEnabled(false);
        inputModeLabel.setText("[잠금 " + sec + "초]");
        inputModeLabel.setForeground(new Color(200, 40, 40));
        showUserBubble(myNickname, "WRONG", sec + "초간 입력 금지!");
    }

    public void onInputUnlock() {
        isInputLocked = false;
        roomInputField.setEnabled(true);
        setRoundInputMode(isRoundActive);
        roomInputField.requestFocusInWindow();
    }

    public void onTypingShare(String userName, String text) {
        if (text == null || text.trim().isEmpty()) {
            for (int i = 0; i < 4; i++) {
                if (userName.equals(userCards[i].getUserName())) {
                    userCards[i].clearTypingBubble();
                    return;
                }
            }
            return;
        }
        showUserBubble(userName, "TYPING", text);
    }

    public void onTeamChatReceived(String sender, String message) {
        if (!currentRoomId.isEmpty()) {
            showUserBubble(sender, "TEAM_CHAT", message);
        }
    }

    public void onWhisperReceived(String sender, String message) {
        if (currentRoomId.isEmpty()) {
            appendLobbyText("[귓속말] " + sender + " -> 나: " + message, new Color(110, 40, 170));
        } else {
            showUserBubble(sender, "WHISPER", message);
        }
    }

    public void onWhisperSent(String target, String message) {
        if (currentRoomId.isEmpty()) {
            appendLobbyText("[귓속말] 나 -> " + target + ": " + message, new Color(110, 40, 170));
        } else {
            showUserBubble(myNickname, "WHISPER", "-> " + target + ": " + message);
        }
    }

    public void onWhisperFail(String reason) {
        JOptionPane.showMessageDialog(this, reason);
    }

    public void onEmoticonReceived(String sender, String emoticonId) {
        if (currentRoomId.isEmpty()) {
            appendLobbyEmoticon(sender, emoticonId);
        } else {
            showUserEmoticonBubble(sender, emoticonId);
        }
    }

    // 서버와 연결이 예기치 않게 끊어졌을 때 로그인 화면으로 복귀
    public void onConnectionLost() {
        if (!isConnected) {
            return;
        }
        isConnected = false;
        currentRoomId = "";
        currentRoomTitle = "";
        objSocket.disconnect();
        currentRoomMode = Protocol.MODE_SOLO;
        pendingRoomMode = Protocol.MODE_SOLO;
        currentHost = "";
        myTeam = Protocol.TEAM_NONE;
        currentRound = 0;
        isGamePlaying = false;
        isReady = false;
        isInputLocked = false;
        isTeamChatMode = false;
        lastSentTyping = "";
        serverTeamWinner = "";
        serverRedScore = "";
        serverBlueScore = "";
        stopNextRoundTimer();
        roomInputField.setEnabled(true);
        changeTeamBtn.setVisible(false);
        teamScoreLabel.setVisible(false);
        setRoundInputMode(false);
        roomTableModel.setRowCount(0);
        for (int i = 0; i < 4; i++) {
            userCards[i].clearUser();
        }
        showScreen(SCREEN_LOGIN);
        JOptionPane.showMessageDialog(this, "서버와의 연결이 끊어졌습니다. 다시 접속해주세요.", "연결 종료", JOptionPane.WARNING_MESSAGE);
    }

    // ===============================
    // 사진 / 효과음 보내기 (ObjSocket, ChatMsg 객체 스트림)
    // ===============================

    // 입력한 서버 주소로 소켓 다시 만들기 (접속 전에만)
    private void setServerAddress(String ip, String port) {
        if (isConnected) {
            return;
        }
        serverIp = ip.trim();
        try {
            serverPort = Integer.parseInt(port.trim());
        } catch (NumberFormatException e) {
            serverPort = SERVER_PORT;
        }
        clientSocket = new ClientSocket(this, serverIp, serverPort);
        objSocket = new ObjSocket(this, serverIp, serverPort + 1);
    }

    // 보내기: 사진 / 효과음 중 고르기
    private void showSendMenu(String roomId) {
        String[] kinds = {"사진", "딩동", "박수", "우우"};
        Object selected = JOptionPane.showInputDialog(this, "보낼 것 선택", "보내기",
                JOptionPane.QUESTION_MESSAGE, null, kinds, kinds[0]);
        if (selected == null) {
            return;
        }
        if (selected.equals("사진")) {
            selectImage(roomId);
        }
        for (int i = 0; i < SOUND_NAMES.length; i++) {
            if (SOUND_NAMES[i].equals(selected)) {
                sendSound(roomId, SOUND_IDS[i], SOUND_NAMES[i]);
            }
        }
    }

    // 효과음 파일을 파일 모드로 전송
    private void sendSound(String roomId, String id, String name) {
        File file = new File("src/sounds/" + id + ".wav");
        if (file.exists() == false) {
            file = new File("sounds/" + id + ".wav");
        }
        if (file.exists() == true) {
            objSocket.sendFile(ObjSocket.KIND_SOUND, roomId, file);
        } else {
            // jar 로 실행하면 jar 안에 있는 효과음 보냄
            InputStream is = ClientGUI.class.getResourceAsStream("/sounds/" + id + ".wav");
            if (is == null) {
                JOptionPane.showMessageDialog(this, "효과음 파일 없음");
                return;
            }
            objSocket.sendFile(ObjSocket.KIND_SOUND, roomId, id + ".wav", is);
        }

        // 서버는 보낸 사람한테는 안 돌려주니까 내 쪽은 바로 재생하고 표시
        SoundManager.play(id + ".wav");
        if (currentRoomId.isEmpty()) {
            appendLobbyText("[효과음] " + myNickname + " : " + name, new Color(40, 90, 170));
        } else {
            for (int i = 0; i < 4; i++) {
                if (myNickname.equals(userCards[i].getUserName())) {
                    userCards[i].showSoundBubble(name);
                }
            }
        }
    }

    // 사진 파일 골라서 이미지 모드로 전송 ([선택하기])
    private void selectImage(String roomId) {
        JFileChooser chooser = new JFileChooser();

        int ret = chooser.showOpenDialog(this);
        if (ret != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = chooser.getSelectedFile();
        if (!file.exists()) {
            JOptionPane.showMessageDialog(this, "파일 없음: " + file.getName());
            return;
        }
        ImageIcon icon = new ImageIcon(file.getAbsolutePath());
        // 그림 파일이 아니면 크기가 -1 로 나옴
        if (icon.getIconWidth() == -1) {
            JOptionPane.showMessageDialog(this, "사진 파일 아님: " + file.getName());
            return;
        }
        // 큰 사진은 그대로 보내면 너무 무거워서 폭 300 으로 줄여서 보냄
        if (icon.getIconWidth() > 300) {
            Image img = icon.getImage();
            Image changeImg = img.getScaledInstance(300, -1, Image.SCALE_SMOOTH);
            icon = new ImageIcon(changeImg);
        }
        String fileName = file.getName();
        objSocket.sendImage(ObjSocket.KIND_IMAGE, roomId, Protocol.sanitizeField(fileName), icon);
    }

    // 로비 채팅창에 그림 출력 (넓은 그림은 줄여서)
    private void printDisplay(ImageIcon icon) {
        lobbyChatPane.setCaretPosition(lobbyChatPane.getDocument().getLength());
        if (icon.getIconWidth() > 300) {
            Image img = icon.getImage();
            Image changeImg = img.getScaledInstance(300, -1, Image.SCALE_SMOOTH);
            icon = new ImageIcon(changeImg);
        }
        lobbyChatPane.insertIcon(icon);
        appendLobbyText("", Color.BLACK);
    }

    // 이미지 모드로 받은 사진 표시
    public void onImage(String sender, String kind, String fileName, ImageIcon icon) {
        if (currentRoomId.isEmpty()) {
            appendLobbyText(sender + " : " + fileName, Color.BLACK);
            printDisplay(icon);
        } else {
            for (int i = 0; i < 4; i++) {
                if (sender.equals(userCards[i].getUserName())) {
                    userCards[i].showImageBubble(icon);
                }
            }
        }
    }

    // 파일 모드로 받은 효과음 표시 (소리는 ObjSocket 에서 재생)
    public void onFile(String sender, String kind, String fileName, byte[] data) {
        if (!ObjSocket.KIND_SOUND.equals(kind)) {
            return;
        }
        String name = fileName;
        for (int i = 0; i < SOUND_IDS.length; i++) {
            if (fileName.equals(SOUND_IDS[i] + ".wav")) {
                name = SOUND_NAMES[i];
            }
        }
        if (currentRoomId.isEmpty()) {
            appendLobbyText("[효과음] " + sender + " : " + name, new Color(40, 90, 170));
        } else {
            for (int i = 0; i < 4; i++) {
                if (sender.equals(userCards[i].getUserName())) {
                    userCards[i].showSoundBubble(name);
                }
            }
        }
    }

    // ===============================
    // 프로그램 시작 메인
    // ===============================
    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                new ClientGUI();
            }
        });
    }
}
