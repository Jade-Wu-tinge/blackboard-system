package com.example.blackboard_system;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BlackboardSystemApplication {

	public static void main(String[] args) {
		SpringApplication.run(BlackboardSystemApplication.class, args);
	}

}
