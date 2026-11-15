package com.example.MhorPorn;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync // send push notifications in the background
public class MhorPornApplication {

	public static void main(String[] args) {
		SpringApplication.run(MhorPornApplication.class, args);
	}

}
