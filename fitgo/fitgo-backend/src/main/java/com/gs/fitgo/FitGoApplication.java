package com.gs.fitgo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;


/**
 * 健行 FitGo 启动类 · 模块化单体（批次 0 脚手架）。
 * 包结构对齐 M-01～M-09；三道防退化约束由 ArchitectureTest 构建期校验。
 */
@SpringBootApplication
@EnableAsync
@EnableScheduling
public class FitGoApplication {
    public static void main(String[] args) {
        SpringApplication.run(FitGoApplication.class, args);
    }
}
