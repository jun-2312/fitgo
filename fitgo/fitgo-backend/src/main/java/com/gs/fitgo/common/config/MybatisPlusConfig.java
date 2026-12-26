package com.gs.fitgo.common.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

/** 数据访问一律走 MyBatis-Plus 参数化查询，禁止字符串拼接 SQL。 */
@Configuration
@MapperScan("com.gs.fitgo.**.repository")
public class MybatisPlusConfig {}
