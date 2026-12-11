package com.scopeclear;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ScopeClearApplication {

	public static void main(String[] args) {
		SpringApplication.run(ScopeClearApplication.class, args);
	}

}
