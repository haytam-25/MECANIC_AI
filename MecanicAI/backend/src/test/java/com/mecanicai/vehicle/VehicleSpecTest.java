package com.mecanicai.vehicle;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class VehicleSpecTest {

	@Test
	void buildsReadableLabels() {
		VehicleSpec full = new VehicleSpec("toyota", "Toyota", "c-hr", "C-HR", 2020, "1.8 Hybrid", Fuel.HIBRIDO, 122,
				null);
		assertThat(full.label()).isEqualTo("Toyota C-HR (2020) · 1.8 Hybrid · 122 CV · Híbrido");

		VehicleSpec onlyFuel = new VehicleSpec(null, "Fiat", null, "Panda", 2008, null, Fuel.GASOLINA, null, null);
		assertThat(onlyFuel.engineLabel()).isEqualTo("Gasolina");

		VehicleSpec nothing = new VehicleSpec(null, "Fiat", null, "Panda", 2008, null, null, null, null);
		assertThat(nothing.engineLabel()).isNull();
		assertThat(nothing.label()).isEqualTo("Fiat Panda (2008)");
	}

	@Test
	void normalizationTrimsAndBlanksBecomeNull() {
		VehicleSpec spec = new VehicleSpec(" ", " SEAT ", "", " Ibiza ", 2010, "  ", null, null, null).normalized();
		assertThat(spec).isEqualTo(new VehicleSpec(null, "SEAT", null, "Ibiza", 2010, null, null, null, null));
	}

	@Test
	void controlCharactersCannotSneakIntoThePromptOrTheEmails() {
		VehicleSpec spec = new VehicleSpec(null, "Seat\r\nBcc: alguien@ejemplo.com", null, "León\u0000", 2016, "1.6\tTDI",
				null, null, null).normalized();
		assertThat(spec.brand()).isEqualTo("Seat Bcc: alguien@ejemplo.com");
		assertThat(spec.model()).isEqualTo("León");
		assertThat(spec.engine()).isEqualTo("1.6 TDI");
	}

	@Test
	void thePlateIsStoredInUpperCaseWithoutSeparators() {
		assertThat(ibiza(" 1234 bcd ").normalized().plate()).isEqualTo("1234BCD");
		assertThat(ibiza("M-1234-ab").normalized().plate()).isEqualTo("M1234AB");
		assertThat(ibiza(" - ").normalized().plate()).isNull();
		assertThat(ibiza(null).normalized().plate()).isNull();
	}

	@Test
	void thePlateIsNotPartOfTheCarOrItsLabels() {
		assertThat(ibiza("1234BCD").sameCar(ibiza(null))).isTrue();
		assertThat(ibiza("1234BCD").sameCar(ibiza("5678FGH"))).isTrue();
		assertThat(ibiza("1234BCD")).isNotEqualTo(ibiza("5678FGH"));
		assertThat(ibiza("1234BCD").label()).isEqualTo("SEAT Ibiza (2010)");
	}

	@Test
	void historicalRepairsDoNotRollBackTheOdometer() {
		Vehicle car = new Vehicle(java.util.UUID.randomUUID(), ibiza("1234BCD"));
		assertThat(car.toSpec().currentKm()).isNull();
		car.recordReading(150_000);
		car.recordReading(70_000);
		car.recordReading(null);
		assertThat(car.toSpec().currentKm()).isEqualTo(150_000);
		assertThat(car.toSpec().sameCar(ibiza(null))).isTrue();
		car.recordReading(155_000);
		assertThat(car.toSpec().currentKm()).isEqualTo(155_000);
		car.correctReading(0);
		assertThat(car.toSpec().currentKm()).isZero();
	}

	private static VehicleSpec ibiza(String plate) {
		return new VehicleSpec(null, "SEAT", null, "Ibiza", 2010, null, null, null, plate);
	}

	@Test
	void fuelIsParsedTolerantly() {
		assertThat(Fuel.parse("Diésel")).contains(Fuel.DIESEL);
		assertThat(Fuel.parse("híbrido enchufable")).contains(Fuel.HIBRIDO_ENCHUFABLE);
		assertThat(Fuel.parse("PHEV")).contains(Fuel.HIBRIDO_ENCHUFABLE);
		assertThat(Fuel.parse("electric")).contains(Fuel.ELECTRICO);
		assertThat(Fuel.parse("gasoline")).contains(Fuel.GASOLINA);
		assertThat(Fuel.parse("vapor")).isEmpty();
		assertThat(Fuel.parse(null)).isEmpty();
	}

}
