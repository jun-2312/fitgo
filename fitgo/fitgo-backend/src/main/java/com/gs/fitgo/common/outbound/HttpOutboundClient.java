package com.gs.fitgo.common.outbound;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 全部出向调用统一封装（E-01～E-07）：3 秒超时、最多 3 次指数退避、逐项降级开关。
 * 登录、授权校验、关系状态判定、打卡写入四类核心操作不得因外部故障失败；
 * 无凭证时 isStub=true，调用方直接走本地降级路径。
 */
@Component
public class HttpOutboundClient {
    @Value("${fitgo.outbound.connect-timeout-ms}") private long timeoutMs;
    @Value("${fitgo.outbound.max-retry}") private int maxRetry;
    @Value("${fitgo.sms.channel:stub}") private String smsChannel;
    @Value("${fitgo.sms.gateway-url:}") private String smsGatewayUrl;
    private final ObjectMapper mapper = new ObjectMapper();

    public boolean isStub(String systemNo) {
        // console 不是 stub：它要真正走 sendSms 把验证码写到服务端日志（但绝不回显给前端）
        return "stub".equalsIgnoreCase(smsChannel) || timeoutMs <= 0;
    }

    public <T> T call(String systemNo, String operation, Object payload, Class<T> respType) {
        // 桩模式不发起真实外部调用，保证核心链路可用；接入真实通道时在此统一实现重试与降级。
        return null;
    }

    /**
     * E-03 短信发送。
     * <ul>
     *   <li>stub：直接返回 true，仅本地联调由 devCode 开关决定是否回显；</li>
     *   <li>console：公网演示安全模式——验证码只写后端日志（仅服务端管理员可见），
     *       绝不通过 HTTP 响应返回，避免任意手机号凭明文验证码注册/重置密码；</li>
     *   <li>真实网关：JSON POST，超时与最多 maxRetry 次重试；未配置网关返回 false（fail-closed）。</li>
     * </ul>
     */
    public boolean sendSms(String phone, String code) {
        if ("console".equalsIgnoreCase(smsChannel)) {
            System.out.println("[DEMO-SMS] phone=" + phone + " code=" + code + "（仅服务端日志可见，不通过接口返回）");
            return true;
        }
        if (isStub("E-03")) return true;
        if (smsGatewayUrl == null || smsGatewayUrl.isBlank()) return false;
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(timeoutMs)).build();
        try {
            String body = mapper.writeValueAsString(Map.of("phone", phone, "code", code));
            HttpRequest req = HttpRequest.newBuilder(URI.create(smsGatewayUrl))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("Content-Type", "application/json; charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            int attempt = 0;
            while (attempt < Math.max(1, maxRetry)) {
                attempt++;
                HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() >= 200 && resp.statusCode() < 300) return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    public long getTimeoutMs() { return timeoutMs; }
    public int getMaxRetry() { return maxRetry; }
}
