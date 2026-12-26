package com.gs.fitgo.integration;

import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * 集成测试开关：检测本机 MySQL(3306) 与 Redis(6379) 是否可达。
 * 本地开发环境与 CI 服务容器均有依赖 → 集成测试真实执行；纯单机跑单测没有依赖时自动跳过，不阻塞构建。
 */
public class InfraAvailableCondition implements ExecutionCondition {
    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
        boolean ok = reachable(3306) && reachable(6379);
        return ok
                ? ConditionEvaluationResult.enabled("MySQL 3306 与 Redis 6379 可达，执行集成测试")
                : ConditionEvaluationResult.disabled("未检测到本机 MySQL/Redis，跳过依赖真实基础设施的集成测试");
    }

    static boolean reachable(int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 400);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
