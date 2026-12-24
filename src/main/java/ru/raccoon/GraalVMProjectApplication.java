package ru.raccoon;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ImportRuntimeHints;

@SpringBootApplication
@ImportRuntimeHints(DatabaseHintsRegistrar.class)
public class GraalVMProjectApplication {

    static void main(String[] args) {
        SpringApplication.run(GraalVMProjectApplication.class, args);
        /*Main.main();*/
    }

}