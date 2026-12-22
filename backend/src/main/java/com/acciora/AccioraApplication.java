package com.acciora;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AccioraApplication {

	public static void main(String[] args) {
		SpringApplication.run(AccioraApplication.class, args);
	}

}
