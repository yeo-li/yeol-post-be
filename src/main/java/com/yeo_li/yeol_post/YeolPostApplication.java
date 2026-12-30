package com.yeo_li.yeol_post;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableJpaAuditing
@EnableScheduling
@EnableAsync
public class YeolPostApplication {

    public static void main(String[] args) {
        // DATETIME 컬럼에 저장되는 발행·방문·반응 시각을 한국 시간으로 통일한다.
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
        SpringApplication.run(YeolPostApplication.class, args);
    }

}
