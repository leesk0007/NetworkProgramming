public final class Protocol {
    private Protocol() {
    }

    // 송신용 구분자
    public static final String DELIM = "|";
    public static final String LIST_DELIM = ";";
    public static final String ITEM_DELIM = ",";

    // 수신용 구분자
    public static final String SEP = "\\|";

    // 아이템 종류
    public static final String ITEM_BAN_INPUT = "BAN_INPUT";
    public static final String ITEM_DOUBLE_SCORE = "DOUBLE_SCORE";

    // 방 모드 및 팀 종류
    public static final String MODE_SOLO = "SOLO";
    public static final String MODE_TEAM = "TEAM";
    public static final String TEAM_NONE = "NONE";
    public static final String TEAM_RED = "RED";
    public static final String TEAM_BLUE = "BLUE";
    public static final String TEAM_DRAW = "DRAW";

    // 명령어
    // 1. 닉네임 설정
    public static final String SET_NAME = "SET_NAME"; // 클 -> 서: SET_NAME|닉네임
    public static final String NAME_OK = "NAME_OK"; // 서 -> 클: NAME_OK
    public static final String NAME_NOT_OK = "NAME_NOT_OK"; // 서 -> 클: NAME_NOT_OK|실패사유
    public static final String QUIT = "QUIT"; // 클 -> 서: QUIT

    // 2. 방
    public static final String REQ_ROOM_LIST = "REQ_ROOM_LIST"; // 클 -> 서: REQ_ROOM_LIST
    public static final String RES_ROOM_LIST = "RES_ROOM_LIST"; // 서 -> 클: RES_ROOM_LIST|방번호,방제목,현재인원/최대인원,상태,공개여부,모드;...
    public static final String CREATE_ROOM = "CREATE_ROOM"; // 클 -> 서: CREATE_ROOM|방제목|비밀번호|모드
    public static final String ENTER_ROOM = "ENTER_ROOM"; // 클 -> 서: ENTER_ROOM|방번호(|비밀번호)
    public static final String ROOM_OK = "ROOM_OK"; // 서 -> 클: ROOM_OK|방번호|방제목|모드
    public static final String ROOM_FAIL = "ROOM_FAIL"; // 서 -> 클: ROOM_FAIL|실패사유
    public static final String LEAVE_ROOM = "LEAVE_ROOM"; // 클 -> 서: LEAVE_ROOM|방번호
    public static final String LEAVE_OK = "LEAVE_OK"; // 서 -> 클: LEAVE_OK
    public static final String USER_LIST = "USER_LIST"; // 서 -> 클: USER_LIST|닉네임,점수,상태,팀;닉네임,점수,상태,팀
    public static final String HOST_CHANGE = "HOST_CHANGE"; // 서 -> 클: HOST_CHANGE|새방장닉네임
    public static final String READY = "READY"; // 클 -> 서: READY|방번호
    public static final String CHANGE_TEAM = "CHANGE_TEAM"; // 클 -> 서: CHANGE_TEAM|방번호

    // 3. 퀴즈
    public static final String GAME_START = "GAME_START"; // 클 -> 서: GAME_START|방번호
    public static final String START_OK = "START_OK"; // 서 -> 클: START_OK
    public static final String START_FAIL = "START_FAIL"; // 서 -> 클: START_FAIL|실패사유
    public static final String SHOW_QUIZ = "SHOW_QUIZ"; // 서 -> 클: SHOW_QUIZ|라운드번호|초성|문제설명
    public static final String SUBMIT_ANSWER = "SUBMIT_ANSWER"; // 클 -> 서: SUBMIT_ANSWER|방번호|입력단어
    public static final String ROUND_END = "ROUND_END"; // 서 -> 클: ROUND_END|정답자닉네임|정답단어|획득점수
    public static final String GAME_OVER = "GAME_OVER"; // 서 -> 클: GAME_OVER|닉네임,점수;닉네임,점수
    public static final String ANSWER_WRONG = "ANSWER_WRONG"; // 서 -> 클: ANSWER_WRONG|입력단어|사유
    public static final String WRONG_BROADCAST = "WRONG_BROADCAST"; // 서 -> 클: WRONG_BROADCAST|유저닉네임|입력단어
    public static final String SCORE_SYNC = "SCORE_SYNC"; // 서 -> 클: SCORE_SYNC|닉네임,점수;닉네임,점수

    // 4. 기타
    public static final String TIMER_TICK = "TIMER_TICK"; // 서 -> 클: TIMER_TICK|남은초
    public static final String HINT_OPEN = "HINT_OPEN"; // 서 -> 클: HINT_OPEN|힌트단계|힌트내용
    public static final String CHAT = "CHAT"; // 클 -> 서: CHAT|방번호|내용, 서 -> 클: CHAT|발신자닉네임|내용
    public static final String TEAM_CHAT = "TEAM_CHAT"; // 클 -> 서: TEAM_CHAT|방번호|내용, 서 -> 클: TEAM_CHAT|발신자닉네임|내용
    public static final String TEAM_RESULT = "TEAM_RESULT"; // 서 -> 클: TEAM_RESULT|우승팀|RED점수|BLUE점수
    public static final String WHISPER = "WHISPER"; // 클 -> 서: WHISPER|대상닉네임|내용, 서 -> 클: WHISPER|발신자닉네임|내용
    public static final String WHISPER_OK = "WHISPER_OK"; // 서 -> 클: WHISPER_OK|대상닉네임|내용
    public static final String WHISPER_FAIL = "WHISPER_FAIL"; // 서 -> 클: WHISPER_FAIL|실패사유
    public static final String EMOTICON = "EMOTICON"; // 클 -> 서: EMOTICON|방번호|이모티콘ID, 서 -> 클: EMOTICON|발신자닉네임|이모티콘ID
    public static final String USE_ITEM = "USE_ITEM"; // 클 -> 서: USE_ITEM|방번호|아이템종류|대상유저
    public static final String ITEM_APPLIED = "ITEM_APPLIED"; // 서 -> 클: ITEM_APPLIED|사용자닉네임|아이템종류|대상유저
    public static final String ITEM_FAIL = "ITEM_FAIL"; // 서 -> 클: ITEM_FAIL|실패사유
    public static final String INPUT_LOCK = "INPUT_LOCK"; // 서 -> 클: INPUT_LOCK|잠금초
    public static final String INPUT_UNLOCK = "INPUT_UNLOCK"; // 서 -> 클: INPUT_UNLOCK
    public static final String TYPING = "TYPING"; // 클 -> 서: TYPING|방번호|입력중인글자
    public static final String TYPING_SHARE = "TYPING_SHARE"; // 서 -> 클: TYPING_SHARE|유저닉네임|입력중인글자
    public static final String ERROR = "ERROR"; // 서 -> 클: ERROR|오류내용

    // 5. 로비 방번호, 이모지, 효과음
    public static final String LOBBY_ROOM_ID = "0";
    public static final String KIND_IMAGE = "IMAGE";
    public static final String KIND_SOUND = "SOUND";

    // 게임 설정 값 (프로토콜 아님, 서버/클라 같이 쓰는 용도)
    public static final int PORT = 54321;
    public static final int MAX_USERS = 4;
    public static final int MIN_START_USERS = 2;
    public static final int TOTAL_ROUNDS = 5;
    public static final int ROUND_SECONDS = 30;
    public static final int HINT1_TIME = 10;
    public static final int HINT2_TIME = 20;
    public static final int HINT3_TIME = 25;
    public static final int NEXT_ROUND_WAIT = 3;
    public static final int SCORE_CORRECT = 10;
    public static final int LOCK_SECONDS = 1;
    public static final int TEAM_MAX = 2;

    // 명령어와 필드를 구분자로 결합하여 전송 문자열 생성
    public static String build(String... parts) {
        return String.join(DELIM, parts);
    }

    // 구분자 포함 여부 검사
    public static boolean hasReservedDelims(String text) {
        if (text == null) {
            return false;
        }
        return text.contains(DELIM) || text.contains(LIST_DELIM) || text.contains(ITEM_DELIM);
    }

    // 메인 구분자 및 줄바꿈 문자를 치환하여 패킷 파싱 깨짐 방지
    public static String sanitizeField(String text) {
        if (text == null) {
            return "";
        }
        return text.replace(DELIM, " ").replace("\n", " ").replace("\r", " ");
    }

    // 101~115 예외 및 버그 발생할 수 있는 케이스 작성 및 보완 - ai 코드 참고
}
