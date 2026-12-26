package com.gs.fitgo.common.idempotency;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 幂等提交（FR-09 / FT-10）：Redis SETNX fitgo:idem:{key} ＋ t_set_record.idempotency_key 唯一索引双重拦截。
 *
 * <p>键的生命周期分两态：</p>
 * <ul>
 *   <li>「处理中」值 = {@code 1}，只表示首个请求已占位；</li>
 *   <li>「已完成」值 = 首次响应 JSON（TTL 10 分钟），重复请求直接回放原结果并带 {@code replayed=true}，
 *       不再报 40905、也不会重复写库。</li>
 * </ul>
 * 这样网络超时重试能拿到与首次完全一致的 sessionId / volumeKg / executionRate，
 * 而不是只看到一条「已提交」的冲突提示；首个请求失败时会 release 键，允许改正后重提。
 */
@Component
public class IdempotencyGuard {
    private static final String PENDING = "1";
    private static final Duration TTL = Duration.ofMinutes(10);
    private static final long DEFAULT_WAIT_MS = 800L;

    private final StringRedisTemplate redis;
    private final String prefix;
    private final ObjectMapper mapper;
    private final long waitMs;

    @Autowired
    public IdempotencyGuard(StringRedisTemplate redis,
                            @Value("${fitgo.redis.idem-prefix}") String prefix,
                            ObjectMapper mapper,
                            @Value("${fitgo.redis.idem-wait-ms:" + DEFAULT_WAIT_MS + "}") long waitMs) {
        this.redis = redis;
        this.prefix = prefix;
        this.mapper = mapper;
        this.waitMs = Math.max(0, waitMs);
    }

    /** 兼容手工构造（不等待并发首个请求落结果）。 */
    public IdempotencyGuard(StringRedisTemplate redis, String prefix) {
        this(redis, prefix, new ObjectMapper().findAndRegisterModules(), 0L);
    }

    /**
     * 尝试占用幂等键。
     *
     * @return 首次请求返回 {@code null}（调用方继续执行业务）；
     *         已完成过的重复请求返回首次结果（带 {@code replayed=true}）；
     *         首个请求仍在处理中则抛 40905 请稍后重试。
     */
    public Replay begin(String key) {
        Boolean first = redis.opsForValue().setIfAbsent(prefix + key, PENDING, TTL);
        if (Boolean.TRUE.equals(first)) return null;
        long deadline = System.currentTimeMillis() + waitMs;
        while (true) {
            String cached = redis.opsForValue().get(prefix + key);
            if (cached != null && !PENDING.equals(cached)) return decode(cached);
            if (System.currentTimeMillis() >= deadline) break;
            try {
                Thread.sleep(80L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new BizException(ErrorCode.STATE_CONFLICT, "请求正在处理中，请稍后重试");
    }

    /** 首次请求成功后写入结果快照；序列化失败时保留「处理中」占位，避免重复请求误重放空结果。 */
    public void complete(String key, Map<String, Object> payload) {
        try {
            Map<String, Object> snapshot = new LinkedHashMap<>(payload == null ? Map.of() : payload);
            snapshot.remove("replayed");
            redis.opsForValue().set(prefix + key, mapper.writeValueAsString(snapshot), TTL);
        } catch (Exception ignore) {
            // 结果快照写失败不影响已提交的业务写入；重复请求会得到「正在处理中，请稍后重试」
        }
    }

    /** 首个请求失败时释放键，允许客户端改正数据后用同键或新键重提。 */
    public void release(String key) {
        redis.delete(prefix + key);
    }

    private Replay decode(String json) {
        try {
            Map<String, Object> body = mapper.readValue(json,
                    new TypeReference<LinkedHashMap<String, Object>>() { });
            body.put("replayed", true);
            return new Replay(body);
        } catch (Exception e) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "请求已提交，请刷新后查看结果");
        }
    }

    /** 回放结果：首次响应的字段 + replayed=true。 */
    public static final class Replay {
        private final Map<String, Object> body;

        public Replay(Map<String, Object> body) {
            this.body = body;
        }

        public Map<String, Object> body() {
            return body;
        }
    }
}
