package com.yoshin;

import org.springframework.boot.SpringApplication;

public class TestYoshinBackendApplication {

	public static void main(String[] args) {
		SpringApplication.from(YoshinBackendApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
