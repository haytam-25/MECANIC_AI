package com.mecanicai.vehicle;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mecanicai.auth.AuthUser;
import com.mecanicai.common.AppException;

import tools.jackson.databind.annotation.JsonDeserialize;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {

	private final VehicleService vehicles;

	public VehicleController(VehicleService vehicles) {
		this.vehicles = vehicles;
	}

	@GetMapping
	public List<VehicleDto> list(@AuthenticationPrincipal AuthUser user) {
		return vehicles.list(user.id());
	}

	@PostMapping
	public VehicleDto create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody VehicleSpec spec) {
		if (spec.currentKm() == null) {
			throw AppException.badRequest("VALIDATION", "Indica los kilómetros actuales del coche.");
		}
		return VehicleDto.from(vehicles.create(user.id(), spec));
	}

	/** Garajes de invitado anteriores al campo de kilometraje, sin conversaciones que importar. */
	@PostMapping("/import")
	public VehicleDto importGuest(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody VehicleSpec spec) {
		return VehicleDto.from(vehicles.create(user.id(), spec));
	}

	public record Kilometers(@NotNull @JsonDeserialize(using = KilometersDeserializer.class) @Min(0) @Max(2_000_000) Integer currentKm) {
	}

	@PatchMapping("/{id}/kilometers")
	public VehicleDto updateKilometers(@AuthenticationPrincipal AuthUser user, @PathVariable UUID id,
			@Valid @RequestBody Kilometers request) {
		return vehicles.updateKilometers(user.id(), id, request.currentKm());
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthUser user, @PathVariable UUID id) {
		vehicles.delete(user.id(), id);
		return ResponseEntity.noContent().build();
	}

}
