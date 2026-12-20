package com.stms;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * STMSApplication – the application object of the client-object relation diagram. It starts the
 * Spring context, which creates the control components (controllers) and the model components'
 * data interfaces; entity objects are then created and loaded on demand.
 */
@SpringBootApplication
public class STMSApplication {

    public static void main(String[] args) {
        SpringApplication.run(STMSApplication.class, args);
    }
}
