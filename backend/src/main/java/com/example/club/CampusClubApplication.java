package com.example.club;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class CampusClubApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusClubApplication.class, args);
    }
}
