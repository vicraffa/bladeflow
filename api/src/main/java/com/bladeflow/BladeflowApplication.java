package com.bladeflow;

import java.time.ZoneOffset;
import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BladeflowApplication {

    public static void main(String[] args) {
        // Instantes sempre em UTC; datas civis e horas de parede em São Paulo via Fuso (ADR-0004).
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.UTC));
        SpringApplication.run(BladeflowApplication.class, args);
    }
}
