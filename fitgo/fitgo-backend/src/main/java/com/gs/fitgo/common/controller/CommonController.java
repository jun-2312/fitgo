package com.gs.fitgo.common.controller;

import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.NotifyPageView;
import com.gs.fitgo.common.api.dto.NotifyView;
import com.gs.fitgo.common.api.dto.PhotoUploadDTO;
import com.gs.fitgo.common.dict.DictService;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.photo.PhotoService;
import com.gs.fitgo.common.security.CurrentUserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** M-09 公用支撑与横切：字典、站内消息、训练照片/视频上传与私有读。 */
@Tag(name = "M-09 公用支撑与横切")
@RestController
@RequestMapping("/api/v1")
public class CommonController {
    private final DictService dict;
    private final NotifyService notify;
    private final PhotoService photos;

    public CommonController(DictService dict, NotifyService notify, PhotoService photos) {
        this.dict = dict;
        this.notify = notify;
        this.photos = photos;
    }

    @Operation(summary = "动作库字典（CMP-05）")
    @GetMapping("/dict/exercises")
    public ApiResponse<List<String>> exercises() { return ApiResponse.ok(dict.exerciseLibrary()); }

    @Operation(summary = "四类授权项字典（默认全关，无一键全选）")
    @GetMapping("/dict/grants")
    public ApiResponse<List<Map<String, Object>>> grants() {
        List<Map<String, Object>> out = new java.util.ArrayList<>();
        for (GrantType t : GrantType.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("grantType", t.name());
            m.put("label", t.getLabel());
            m.put("revokeEffect", t.getRevokeEffect());
            m.put("defaultGranted", false);
            out.add(m);
        }
        return ApiResponse.ok(out);
    }

    @Operation(summary = "P-20 站内消息中心（最近 20 条，原始字符串，兼容旧前端）")
    @GetMapping("/notify/me")
    public ApiResponse<List<String>> messages() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        return ApiResponse.ok(u == null ? List.of() : notify.listRecent(u.getUserId()));
    }

    @Operation(summary = "附属：站内消息结构化视图（按事件类型分组用，含已读状态）")
    @GetMapping("/notify/structured")
    public ApiResponse<List<NotifyView>> structuredMessages() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        return ApiResponse.ok(u == null ? List.of() : notify.listStructured(u.getUserId()));
    }

    @Operation(summary = "附属：站内消息游标分页（beforeId 为空取最新一页，limit 1~50，带未读数）")
    @GetMapping("/notify/page")
    public ApiResponse<NotifyPageView> messagesPage(@RequestParam(required = false) Long beforeId,
                                                    @RequestParam(required = false, defaultValue = "20") int limit) {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return ApiResponse.ok(notify.page(u.getUserId(), beforeId, limit));
    }

    @Operation(summary = "附属：站内消息未读数（顶栏角标轮询，不加载消息体）")
    @GetMapping("/notify/unread")
    public ApiResponse<Map<String, Object>> unreadCount() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return ApiResponse.ok(Map.of("unread", notify.unreadCount(u.getUserId())));
    }

    @Operation(summary = "附属：标记站内消息已读（ids 指定单条/多条，all=true 全部已读）")
    @PostMapping("/notify/read")
    public ApiResponse<Map<String, Object>> markRead(@RequestBody(required = false) Map<String, Object> body) {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        boolean all = body != null && Boolean.TRUE.equals(body.get("all"));
        List<String> ids = new ArrayList<>();
        if (body != null && body.get("ids") instanceof List<?> list) {
            for (Object o : list) if (o != null) ids.add(String.valueOf(o));
        }
        notify.markRead(u.getUserId(), ids, all);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("unread", notify.unreadCount(u.getUserId()));
        return ApiResponse.ok(out);
    }

    @Operation(summary = "上传训练照片或视频（可选凭证，≤10 MB，按文件头校验类型）")
    @PostMapping(value = "/photos/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<PhotoUploadDTO> uploadPhoto(@RequestParam("file") MultipartFile file) {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return ApiResponse.ok(photos.store(u.getUserId(), file));
    }

    @Operation(summary = "照片/视频私有读（签名 URL 校验；支持 Range 供视频播放与拖动）")
    @GetMapping("/photos/stub/**")
    public ResponseEntity<byte[]> stubPhoto(HttpServletRequest request,
                                            @RequestParam long exp,
                                            @RequestParam String sig,
                                            @RequestHeader(value = HttpHeaders.RANGE, required = false) String range) {
        String uri = request.getRequestURI();
        int idx = uri.indexOf("/photos/stub/");
        String key = idx < 0 ? "" : URLDecoder.decode(uri.substring(idx + "/photos/stub/".length()),
                StandardCharsets.UTF_8);
        if (key.isBlank() || !photos.verify(key, exp, sig)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        PhotoService.StoredMedia media = photos.load(key);
        if (media == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).build();

        byte[] data = media.data();
        long total = data.length;
        if (range != null && range.startsWith("bytes=") && total > 0) {
            long start = 0;
            long end = total - 1;
            String spec = range.substring(6).split(",")[0].trim();
            int dash = spec.indexOf('-');
            try {
                if (dash >= 0) {
                    String from = spec.substring(0, dash).trim();
                    String to = spec.substring(dash + 1).trim();
                    if (from.isEmpty()) {
                        long suffix = Long.parseLong(to);
                        start = Math.max(0, total - suffix);
                    } else {
                        start = Long.parseLong(from);
                        if (!to.isEmpty()) end = Long.parseLong(to);
                    }
                }
            } catch (NumberFormatException e) {
                start = 0;
                end = total - 1;
            }
            if (start < 0 || start > end || start >= total) {
                return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE)
                        .header(HttpHeaders.CONTENT_RANGE, "bytes */" + total).build();
            }
            end = Math.min(end, total - 1);
            byte[] slice = Arrays.copyOfRange(data, (int) start, (int) end + 1);
            return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                    .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                    .header(HttpHeaders.CONTENT_RANGE, "bytes " + start + "-" + end + "/" + total)
                    .header(HttpHeaders.CACHE_CONTROL, "private, max-age=300")
                    .contentType(MediaType.parseMediaType(media.contentType()))
                    .contentLength(slice.length)
                    .body(slice);
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=300")
                .contentType(MediaType.parseMediaType(media.contentType()))
                .contentLength(data.length)
                .body(data);
    }
}
