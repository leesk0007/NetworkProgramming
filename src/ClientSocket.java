import javax.swing.SwingUtilities;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;

public class ClientSocket {

    private String serverIp;
    private int serverPort;
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private ClientGUI gui;
    private boolean isRunning = false;

    // gui 객체랑 서버 정보를 받아서 초기화 하기
    public ClientSocket(ClientGUI gui, String serverIp, int serverPort) {
        this.gui = gui;
        this.serverIp = serverIp;
        this.serverPort = serverPort;
    }

    // 서버랑 소켓 연결 시도
    public boolean connect() {
        try {
            socket = new Socket(serverIp, serverPort);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
            // 출력도 UTF-8 맞춰줘야 한글 안깨짐
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true);
            isRunning = true;

            // 서버 메시지를 계속 받을 수 있는 백그라운드 스레드
            Thread thread = new Thread(new Runnable() {
                @Override
                public void run() {
                    listen();
                }
            });

            thread.start();

            return true;
        } catch (Exception e) {
            System.err.println("[클라이언트 소켓] 서버 연결 실패: " + e.getMessage());
            return false;
        }
    }

    // 서버로 메시지 한 라인 전송
    public void sendMessage(String message) {
        if (out != null) {
            out.println(message);
        }
    }

    // 서버 메세지 받기 위해서 대기시킴
    private void listen() {
        boolean unexpectedDisconnect = false;
        try {
            String line;
            while (isRunning && (line = in.readLine()) != null) {
                System.out.println("[서버 수신] " + line);
                handleServerMessage(line);
            }
            if (isRunning) {
                unexpectedDisconnect = true;
            }
        } catch (Exception e) {
            if (isRunning) {
                unexpectedDisconnect = true;
                System.err.println("[클라이언트 소켓] 연결 끊김: " + e.getMessage());
            }
        } finally {
            disconnect();
            if (unexpectedDisconnect) {
                SwingUtilities.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        gui.onConnectionLost();
                    }
                });
            }
        }
    }

    // 서버로 부터 받은 프로토콜 파싱하고 이를 GUI 반영
    private void handleServerMessage(String message) {
        String[] tokens = message.split(Protocol.SEP, -1);
        if (tokens.length == 0) {
            return;
        }
        String command = tokens[0];

        // 화면 새로고침 해주기 EDT 스레드에서 (서버로부터 응답 받으면)
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                switch (command) {
                    case Protocol.NAME_OK: // 닉네임 설정 성공하면 로비로 화면 전환
                        gui.onLoginSuccess();
                        break;

                    case Protocol.NAME_NOT_OK: // 실패하면 알림창 표시
                        String reason = tokens.length > 1 ? tokens[1] : "닉네임 설정 실패";
                        gui.onLoginFail(reason);
                        break;

                    case Protocol.RES_ROOM_LIST: // 방 목록 받으면 로비 화면에서 방 목록 갱신
                        String roomData = tokens.length > 1 ? tokens[1] : "";
                        gui.updateRoomList(roomData);
                        break;

                    case Protocol.CHAT: // 채팅 받으면 채팅창에 추가 (CHAT|발신자|내용) <- 이런 양식으로
                        if (tokens.length >= 3) {
                            gui.appendChatMessage(tokens[1], tokens[2]);
                        }
                        break;

                    case Protocol.ROOM_OK: // 방 입장/생성 성공 -> 게임방 화면으로 전환 (ROOM_OK|방번호|방제목(|모드))
                        String roomId = tokens.length > 1 ? tokens[1] : "";
                        String roomTitle = tokens.length > 2 ? tokens[2] : "";
                        String roomMode = tokens.length > 3 ? tokens[3] : "";
                        gui.onEnterRoomSuccess(roomId, roomTitle, roomMode);
                        break;

                    case Protocol.ROOM_FAIL: // 방 입장 실패 알림 - 이미 꽉차있거나, 방이 없어졌을때?
                        String failMsg = tokens.length > 1 ? tokens[1] : "방 입장에 실패했습니다.";
                        gui.onRoomFail(failMsg);
                        break;

                    case Protocol.LEAVE_OK: // 방 나가기 확인 받으면 로비로 이동
                        gui.onLeaveRoomSuccess();
                        break;

                    case Protocol.USER_LIST: // 방 참가자 목록 갱신 (USER_LIST|닉네임,점수;닉네임,점수)
                        String userData = tokens.length > 1 ? tokens[1] : "";
                        gui.updateRoomUsers(userData);
                        break;

                    case Protocol.HOST_CHANGE: // 방장 바뀜 알림
                        if (tokens.length > 1) {
                            gui.onHostChanged(tokens[1]);
                        }
                        break;

                    case Protocol.START_OK: // 게임 시작
                        gui.onGameStart();
                        break;

                    case Protocol.START_FAIL: // 시작 못할 때 (방장 아니거나 인원 부족)
                        String startFail = tokens.length > 1 ? tokens[1] : "게임을 시작할 수 없습니다.";
                        gui.onStartFail(startFail);
                        break;

                    case Protocol.SHOW_QUIZ: // 문제 출제 (SHOW_QUIZ|라운드|초성|설명)
                        if (tokens.length >= 4) {
                            gui.onShowQuiz(tokens[1], tokens[2], tokens[3]);
                        }
                        break;

                    case Protocol.TIMER_TICK: // 남은 시간 1초씩 줄어들기
                        if (tokens.length > 1) {
                            gui.onTimerTick(tokens[1]);
                        }
                        break;

                    case Protocol.HINT_OPEN: // 힌트 공개 (HINT_OPEN|단계|내용)
                        if (tokens.length >= 3) {
                            gui.onHintOpen(tokens[1], tokens[2]);
                        }
                        break;

                    case Protocol.ANSWER_WRONG: // 내가 틀렸을 때
                        if (tokens.length >= 3) {
                            gui.onAnswerWrong(tokens[1], tokens[2]);
                        }
                        break;

                    case Protocol.WRONG_BROADCAST: // 다른 사람 틀렸을 때
                        if (tokens.length >= 3) {
                            gui.onWrongBroadcast(tokens[1], tokens[2]);
                        }
                        break;

                    case Protocol.ROUND_END: // 라운드 끝남 (ROUND_END|정답자|정답|점수)
                        if (tokens.length >= 4) {
                            gui.onRoundEnd(tokens[1], tokens[2], tokens[3]);
                        }
                        break;

                    case Protocol.SCORE_SYNC: // 점수판 동기화
                        String scoreData = tokens.length > 1 ? tokens[1] : "";
                        gui.onScoreSync(scoreData);
                        break;

                    case Protocol.GAME_OVER: // 게임 최종 종료
                        String finalData = tokens.length > 1 ? tokens[1] : "";
                        gui.onGameOver(finalData);
                        break;

                    case Protocol.ITEM_APPLIED: // 아이템 사용 적용 (ITEM_APPLIED|사용자|아이템종류|대상)
                        if (tokens.length >= 4) {
                            gui.onItemApplied(tokens[1], tokens[2], tokens[3]);
                        }
                        break;

                    case Protocol.ITEM_FAIL: // 아이템 사용 실패
                        String itemFail = tokens.length > 1 ? tokens[1] : "아이템을 사용할 수 없습니다.";
                        gui.onItemFail(itemFail);
                        break;

                    case Protocol.INPUT_LOCK: // 입력 금지 아이템 피격 (INPUT_LOCK|잠금초)
                        String lockSec = tokens.length > 1 ? tokens[1] : "1";
                        gui.onInputLock(lockSec);
                        break;

                    case Protocol.INPUT_UNLOCK: // 입력 금지 해제
                        gui.onInputUnlock();
                        break;

                    case Protocol.TYPING_SHARE: // 다른 참가자 실시간 타이핑 공유 (TYPING_SHARE|닉네임|글자)
                        if (tokens.length >= 2) {
                            String typingText = tokens.length >= 3 ? tokens[2] : "";
                            gui.onTypingShare(tokens[1], typingText);
                        }
                        break;

                    case Protocol.TEAM_CHAT: // 팀 전용 채팅 (TEAM_CHAT|발신자|내용)
                        if (tokens.length >= 3) {
                            gui.onTeamChatReceived(tokens[1], tokens[2]);
                        }
                        break;

                    case Protocol.TEAM_RESULT: // 팀전 종료 결과 (TEAM_RESULT|우승팀|RED점수|BLUE점수)
                        if (tokens.length >= 4) {
                            gui.onTeamResult(tokens[1], tokens[2], tokens[3]);
                        }
                        break;

                    case Protocol.WHISPER: // 귓속말 수신 (WHISPER|발신자|내용)
                        if (tokens.length >= 3) {
                            gui.onWhisperReceived(tokens[1], tokens[2]);
                        }
                        break;

                    case Protocol.WHISPER_OK: // 귓속말 전송 확인 (WHISPER_OK|대상|내용)
                        if (tokens.length >= 3) {
                            gui.onWhisperSent(tokens[1], tokens[2]);
                        }
                        break;

                    case Protocol.WHISPER_FAIL: // 귓속말 전송 실패
                        String whisperFail = tokens.length > 1 ? tokens[1] : "귓속말을 보낼 수 없습니다.";
                        gui.onWhisperFail(whisperFail);
                        break;

                    case Protocol.EMOTICON: // 이모티콘 수신 (EMOTICON|발신자|이모티콘ID)
                        if (tokens.length >= 3) {
                            gui.onEmoticonReceived(tokens[1], tokens[2]);
                        }
                        break;

                    case Protocol.ERROR: // 서버 에러 메시지 오면 팝업 띄우기
                        String errMsg = tokens.length > 1 ? tokens[1] : "알 수 없는 오류";
                        gui.onServerError(errMsg);
                        break;

                    default:
                        System.out.println("[클라이언트 소켓] 미처리 명령어: " + command);
                        break;
                }
            }
        });
    }

    // 소켓 종료, 스트림 종료
    public void disconnect() {
        isRunning = false;
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (Exception ignored) {}
    }
}
