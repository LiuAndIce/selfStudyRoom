package cn.sias.study;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.Bean;
import java.time.Clock;

@EnableScheduling
@SpringBootApplication
public class StudyApp {
    public static void main(String[] args) { SpringApplication.run(StudyApp.class,args); }
    @Bean Clock clock() { return Clock.systemUTC(); }
}
