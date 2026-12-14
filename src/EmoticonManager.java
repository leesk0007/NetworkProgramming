import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public final class EmoticonManager {

    public static final String[] EMOTICON_IDS = {
            "smile", "cry", "angry", "thumb", "question", "clap"
    };

    public static final String[] EMOTICON_LABELS = {
            "웃음", "울음", "화남", "최고", "물음표", "박수"
    };

    private static final Map<String, ImageIcon> iconCache = new HashMap<>();

    private EmoticonManager() {
    }

    // 이모티콘 ID에 해당하는 ImageIcon을 지정 크기로 반환 (캐시 재사용)
    public static ImageIcon getIcon(String id, int size) {
        if (id == null || id.trim().isEmpty()) {
            return null;
        }
        String key = id + "_" + size;
        if (iconCache.containsKey(key)) {
            return iconCache.get(key);
        }

        try {
            BufferedImage raw = loadRawImage(id);
            if (raw == null) {
                return null;
            }
            Image scaled = raw.getScaledInstance(size, size, Image.SCALE_SMOOTH);
            ImageIcon icon = new ImageIcon(scaled);
            iconCache.put(key, icon);
            return icon;
        } catch (Exception e) {
            System.err.println("[이모티콘] 로드 실패 (" + id + "): " + e.getMessage());
            return null;
        }
    }

    public static String getLabel(String id) {
        for (int i = 0; i < EMOTICON_IDS.length; i++) {
            if (EMOTICON_IDS[i].equals(id)) {
                return EMOTICON_LABELS[i];
            }
        }
        return id;
    }

    // 클래스패스 -> src/emoticons -> emoticons 순으로 파일 탐색
    private static BufferedImage loadRawImage(String id) throws Exception {
        String fileName = id + ".png";
        InputStream res = EmoticonManager.class.getResourceAsStream("/emoticons/" + fileName);
        if (res != null) {
            try {
                return ImageIO.read(res);
            } finally {
                res.close();
            }
        }

        File srcFile = new File("src/emoticons/" + fileName);
        if (srcFile.exists()) {
            return ImageIO.read(srcFile);
        }

        File localFile = new File("emoticons/" + fileName);
        if (localFile.exists()) {
            return ImageIO.read(localFile);
        }

        return null;
    }
}
