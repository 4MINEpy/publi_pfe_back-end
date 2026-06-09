package com.tunisys.pfe2026;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class Pfe2026Application {

	public static void main(String[] args) {
		SpringApplication.run(Pfe2026Application.class, args);
	}

}
