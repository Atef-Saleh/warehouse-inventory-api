package io.github.atefsaleh.inventory;

import org.springframework.boot.SpringApplication;

public class TestWarehouseInventoryApiApplication {

	public static void main(String[] args) {
		SpringApplication.from(WarehouseInventoryApiApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
