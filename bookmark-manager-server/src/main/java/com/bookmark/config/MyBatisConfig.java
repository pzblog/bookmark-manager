package com.bookmark.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@MapperScan("com.bookmark.mapper")
public class MyBatisConfig {
}
