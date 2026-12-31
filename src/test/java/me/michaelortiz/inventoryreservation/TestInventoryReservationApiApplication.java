package me.michaelortiz.inventoryreservation;

import org.springframework.boot.SpringApplication;

public class TestInventoryReservationApiApplication {

	public static void main(String[] args) {
		SpringApplication.from(InventoryReservationApiApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
