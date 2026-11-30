package com.infivitt.cbt.exam;

import com.infivitt.cbt.exam.service.ExamProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ExamProperties.class)
public class ExamConfig {}
