package com.gs.fitgo.common.photo;

import com.gs.fitgo.common.api.dto.PhotoCredentialDTO;
import com.gs.fitgo.common.api.dto.PhotoUploadDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.util.DesensitizeUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * CMP-04 文件与照片（E-02 对象存储）：本地落盘 + 带时效签名的私有读取 URL，只存 photo_key。
 *
 * <p>真实上传：校验文件头魔数（不信任扩展名与浏览器 Content-Type），只接受常见图片/视频，
 * 生成随机 key 存到 {@code fitgo.oss.upload-dir}；不保存任何公开链接。
 * 旧版签发上传凭证（桩 URL）仍保留，兼容未升级的调用方。
 */
@Service
public class PhotoService {
    /** 单文件上限：与 spring.servlet.multipart.max-file-size 保持一致，双保险。 */
    public static final long MAX_BYTES = 10L * 1024 * 1024;
    /** 单次打卡最多可附带的照片/视频数量（多张照片 + 短视频混合）。 */
    public static final int MAX_MEDIA = 9;
    /** 单个对象 key 允许的字符集：字母数字与 _ . / -，防止异常字符拼进签名 URL 或落库。 */
    private static final Pattern KEY_PATTERN = Pattern.compile("[A-Za-z0-9_./-]+");

    @Value("${fitgo.oss.upload-ttl}") private long uploadTtl;
    @Value("${fitgo.oss.download-ttl}") private long downloadTtl;
    @Value("${fitgo.oss.bucket}") private String bucket;
    @Value("${fitgo.oss.secret-key:fitgo-local-stub}") private String secret;
    @Value("${fitgo.oss.upload-dir:./output/uploads}") private String uploadDir;

    public PhotoCredentialDTO issueUploadCredential(String photoKey) {
        PhotoCredentialDTO dto = new PhotoCredentialDTO();
        dto.setBucket(bucket);
        dto.setKey(photoKey);
        dto.setExpiresIn(uploadTtl);
        dto.setUploadUrl("/api/v1/photos/stub/" + photoKey
                + "?exp=" + (System.currentTimeMillis() / 1000 + uploadTtl)
                + "&sig=" + sign(photoKey, System.currentTimeMillis() / 1000 + uploadTtl));
        return dto;
    }

    public String issueDownloadUrl(String photoKey) {
        if (photoKey == null || photoKey.isBlank()) return "";
        long exp = System.currentTimeMillis() / 1000 + downloadTtl;
        return "/api/v1/photos/stub/" + photoKey + "?exp=" + exp + "&sig=" + sign(photoKey, exp);
    }

    /** 校验签名与有效期；key 必须完整参与签名，禁止只校验前缀。 */
    public boolean verify(String photoKey, long exp, String sig) {
        if (photoKey == null || photoKey.isBlank() || sig == null) return false;
        return exp >= System.currentTimeMillis() / 1000 && sign(photoKey, exp).equals(sig);
    }

    /** 把落库的「逗号分隔多 key」拆成列表；单 key 旧数据同样兼容，空值返回空列表。 */
    public static List<String> splitKeys(String joined) {
        if (joined == null || joined.isBlank()) return List.of();
        List<String> out = new ArrayList<>();
        for (String part : joined.split(",")) {
            String k = part.trim();
            if (!k.isEmpty() && !out.contains(k)) out.add(k);
        }
        return out;
    }

    /**
     * 校验一组照片/视频 key：数量 1~MAX_MEDIA、每个 key ≤120 且只含安全字符。
     * 合法返回 null，不合法返回可直接展示给学员的中文原因。
     */
    public static String validateKeys(String joined) {
        List<String> keys = splitKeys(joined);
        if (keys.isEmpty()) return "训练照片/视频凭证不合法，请重新上传";
        if (keys.size() > MAX_MEDIA) return "一次打卡最多保存 " + MAX_MEDIA + " 个照片或视频";
        for (String k : keys) {
            if (k.length() > 120 || !KEY_PATTERN.matcher(k).matches()) {
                return "训练照片/视频凭证不合法，请重新上传";
            }
        }
        return null;
    }

    /**
     * 接收头像图片并落盘：仅接受图片（JPG/PNG/GIF/WebP），拒绝视频与非图片文件；
     * key 归属到 avatar/{role}/{ownerId}/，返回带时效签名的读取地址。
     */
    public PhotoUploadDTO storeAvatar(Long ownerId, String role, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择要上传的头像图片");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BizException(ErrorCode.PARAM_INVALID, "头像图片不能超过 10 MB");
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件读取失败，请重试");
        }
        if (data.length == 0) throw new BizException(ErrorCode.PARAM_INVALID, "请选择要上传的头像图片");
        MediaKind kind = detect(data);
        if (kind == null || !"IMAGE".equals(kind.mediaType)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "头像仅支持 JPG / PNG / GIF / WebP 图片");
        }
        String roleDir = role == null ? "user" : role.toLowerCase(Locale.ROOT);
        String key = "avatar/" + roleDir + "/" + (ownerId == null ? "0" : ownerId) + "/"
                + UUID.randomUUID().toString().replace("-", "") + "." + kind.ext;
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, data);
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "头像保存失败，请重试");
        }
        PhotoUploadDTO out = new PhotoUploadDTO();
        out.setKey(key);
        out.setUrl(issueDownloadUrl(key));
        out.setName(cleanName(file.getOriginalFilename(), kind.ext));
        out.setContentType(kind.contentType);
        out.setMediaType(kind.mediaType);
        out.setSize(data.length);
        return out;
    }

    /** 删除旧头像文件：只允许删除 avatar/ 前缀且落在上传根目录内的文件，失败静默忽略。 */
    public void deleteAvatar(String key) {
        if (key == null || !key.startsWith("avatar/")) return;
        try {
            Path root = root();
            Path p = root.resolve(key).normalize();
            if (p.startsWith(root)) Files.deleteIfExists(p);
        } catch (IOException | RuntimeException ignored) {
            // 旧文件清理失败不影响新头像保存
        }
    }

    /**
     * 接收训练照片/视频并落盘。按文件头判定真实类型（JPG/PNG/GIF/WebP 图片，MP4/MOV/WebM 视频），
     * 生成随机 key，返回带时效签名的读取地址。
     */
    public PhotoUploadDTO store(Long ownerId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择要上传的照片或视频");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BizException(ErrorCode.PARAM_INVALID, "照片或视频不能超过 10 MB");
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件读取失败，请重试");
        }
        if (data.length == 0) throw new BizException(ErrorCode.PARAM_INVALID, "请选择要上传的照片或视频");
        MediaKind kind = detect(data);
        if (kind == null) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "仅支持 JPG / PNG / GIF / WebP 图片或 MP4 / MOV / WebM 视频");
        }
        String key = "checkin/" + (ownerId == null ? "0" : ownerId) + "/"
                + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "/"
                + UUID.randomUUID().toString().replace("-", "") + "." + kind.ext;
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, data);
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件保存失败，请重试");
        }
        PhotoUploadDTO out = new PhotoUploadDTO();
        out.setKey(key);
        out.setUrl(issueDownloadUrl(key));
        out.setName(cleanName(file.getOriginalFilename(), kind.ext));
        out.setContentType(kind.contentType);
        out.setMediaType(kind.mediaType);
        out.setSize(data.length);
        return out;
    }

    /** 读取已落盘文件；key 越界或文件不存在返回 null，不抛目录信息。 */
    public StoredMedia load(String key) {
        if (key == null || key.isBlank()) return null;
        Path root = root();
        Path p = root.resolve(key).normalize();
        if (!p.startsWith(root)) return null;
        try {
            if (!Files.isRegularFile(p)) return null;
            return new StoredMedia(Files.readAllBytes(p), contentTypeOf(key));
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private Path resolve(String key) {
        Path root = root();
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "非法的文件定位");
        }
        return target;
    }

    private Path root() {
        return Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    private static String cleanName(String original, String ext) {
        String name = original == null ? "" : original.replaceAll("[\\\\/\\r\\n\\t]", " ").trim();
        if (name.isEmpty()) name = "训练凭证." + ext;
        return name.length() > 80 ? name.substring(0, 80) : name;
    }

    private static String contentTypeOf(String key) {
        String low = key.toLowerCase(Locale.ROOT);
        if (low.endsWith(".jpg") || low.endsWith(".jpeg")) return "image/jpeg";
        if (low.endsWith(".png")) return "image/png";
        if (low.endsWith(".gif")) return "image/gif";
        if (low.endsWith(".webp")) return "image/webp";
        if (low.endsWith(".webm")) return "video/webm";
        if (low.endsWith(".mov")) return "video/quicktime";
        return "video/mp4";
    }

    /** 魔数识别：扩展名与浏览器 Content-Type 都可以伪造，不信任它们。 */
    private static MediaKind detect(byte[] d) {
        if (d == null || d.length < 12) return null;
        if ((d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
            return new MediaKind("IMAGE", "image/jpeg", "jpg");
        }
        if ((d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G'
                && (d[4] & 0xFF) == 0x0D && (d[5] & 0xFF) == 0x0A
                && (d[6] & 0xFF) == 0x1A && (d[7] & 0xFF) == 0x0A) {
            return new MediaKind("IMAGE", "image/png", "png");
        }
        if (d[0] == 'G' && d[1] == 'I' && d[2] == 'F' && d[3] == '8') {
            return new MediaKind("IMAGE", "image/gif", "gif");
        }
        if (d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') {
            return new MediaKind("IMAGE", "image/webp", "webp");
        }
        // ISO BMFF（MP4 / MOV）：第 4~8 字节为 ftyp，品牌在 8~12
        if (d[4] == 'f' && d[5] == 't' && d[6] == 'y' && d[7] == 'p') {
            String brand = new String(d, 8, 4, StandardCharsets.US_ASCII).toLowerCase(Locale.ROOT);
            if (brand.startsWith("qt")) return new MediaKind("VIDEO", "video/quicktime", "mov");
            return new MediaKind("VIDEO", "video/mp4", "mp4");
        }
        // EBML（WebM）
        if ((d[0] & 0xFF) == 0x1A && (d[1] & 0xFF) == 0x45
                && (d[2] & 0xFF) == 0xDF && (d[3] & 0xFF) == 0xA3) {
            return new MediaKind("VIDEO", "video/webm", "webm");
        }
        return null;
    }

    private String sign(String key, long exp) {
        return DesensitizeUtil.digest(bucket + ":" + key + ":" + exp + ":" + secret).substring(0, 32);
    }

    private record MediaKind(String mediaType, String contentType, String ext) {}

    /** 读取结果：字节与 Content-Type，由接口层负责 Range 切片。 */
    public record StoredMedia(byte[] data, String contentType) {}
}
