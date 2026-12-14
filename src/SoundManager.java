import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineListener;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.InputStream;

public final class SoundManager {

    public static final String CORRECT = "correct.wav";
    public static final String WRONG = "wrong.wav";
    public static final String ROUND_NEXT = "round_next.wav";

    private SoundManager() {
    }

    // 효과음을 별도 스레드에서 비동기로 재생 (UI 멈춤 방지)
    public static void play(final String fileName) {
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    AudioInputStream audioStream = openAudioStream(fileName);
                    if (audioStream == null) {
                        System.err.println("[효과음] 파일을 찾을 수 없음: " + fileName);
                        return;
                    }

                    final Clip clip = AudioSystem.getClip();
                    clip.open(audioStream);
                    clip.addLineListener(new LineListener() {
                        @Override
                        public void update(LineEvent event) {
                            if (event.getType() == LineEvent.Type.STOP) {
                                clip.close();
                            }
                        }
                    });
                    clip.start();
                } catch (Exception e) {
                    System.err.println("[효과음] 재생 실패 (" + fileName + "): " + e.getMessage());
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    // 클래스패스 리소스 -> src/sounds -> sounds 순서로 파일 탐색
    private static AudioInputStream openAudioStream(String fileName) throws Exception {
        InputStream res = SoundManager.class.getResourceAsStream("/sounds/" + fileName);
        if (res != null) {
            return AudioSystem.getAudioInputStream(new BufferedInputStream(res));
        }

        File srcFile = new File("src/sounds/" + fileName);
        if (srcFile.exists()) {
            return AudioSystem.getAudioInputStream(srcFile);
        }

        File localFile = new File("sounds/" + fileName);
        if (localFile.exists()) {
            return AudioSystem.getAudioInputStream(localFile);
        }

        return null;
    }
}
