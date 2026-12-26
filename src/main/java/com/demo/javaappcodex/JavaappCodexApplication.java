package com.demo.javaappcodex;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class JavaappCodexApplication {

	public static void main(String[] args) {
		SpringApplication.run(JavaappCodexApplication.class, args);
	}

}
